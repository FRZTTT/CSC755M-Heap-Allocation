
package benchmark;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import model.MemoryConfig;
import model.MemoryRequest;

public class WorkloadGenerator {

    // =========================================
    // WORKLOAD CONFIGURATIONS
    // =========================================

    public enum SizeDistribution {
        SMALL,
        LARGE,
        MIXED
    }

    public enum ReleasePattern {
        RANDOM,
        GROUPED
    }

    private static final long SMALL_MAX_BYTES = 10 * 1024L;

    private static final double TARGET_OCCUPANCY = 0.90;
    private static final double PARTIAL_RELEASE_PROBABILITY = 0.10;
    private static final double LARGE_REQUEST_PROBABILITY = 0.10;

    private final MemoryConfig config;

    private final SizeDistribution sizeDistribution;
    private final ReleasePattern releasePattern;

    private final SplittableRandom random;

    private final long seed;

    // =========================================
    // REPRESENT A LIVE ALLOCATION SEGMENT
    // =========================================

    private static class LiveSegment {

        long allocationId;
        int processId;
        int offset;
        int blockCount;

        LiveSegment(
                long allocationId,
                int processId,
                int offset,
                int blockCount) {

            this.allocationId = allocationId;
            this.processId = processId;
            this.offset = offset;
            this.blockCount = blockCount;
        }
    }

    // =========================================
    // CONSTRUCTOR
    // =========================================

    public WorkloadGenerator(
            MemoryConfig config,
            SizeDistribution sizeDistribution,
            ReleasePattern releasePattern,
            long seed) {

        this.config = config;
        this.sizeDistribution = sizeDistribution;
        this.releasePattern = releasePattern;
        this.seed = seed;

        this.random = new SplittableRandom(seed);
    }

    // =========================================
    // GENERATE REQUEST SEQUENCE
    // =========================================

    public List<MemoryRequest> generate(int requestCount) {

        if (requestCount <= 0) {

            throw new IllegalArgumentException(
                "Request count must be positive."
            );
        }

        // Reset the seed for reproducible generation.
        // Each generate() call produces the same workload.
        SplittableRandom rng =
            new SplittableRandom(seed);

        List<MemoryRequest> requests =
            new ArrayList<>(requestCount);

        List<LiveSegment> liveSegments =
            new ArrayList<>();

        long nextAllocationId = 1;

        long liveBlocks = 0;

        long targetBlocks = Math.max(
            1L,
            (long) Math.floor(
                config.getTotalBlocks() * TARGET_OCCUPANCY
            )
        );

        while (requests.size() < requestCount) {

            // Allocate when below the target occupancy,
            // or when no live allocations exist.
            boolean shouldAllocate =
                liveSegments.isEmpty()
                || liveBlocks < targetBlocks;

            if (shouldAllocate) {

                int processId =
                    1 + rng.nextInt(config.getProcessCount());

                long requestedBytes =
                    generateRequestSize(rng);

                int needed = (int)
                    config.blocksNeeded(requestedBytes);

                long allocationId = nextAllocationId++;

                requests.add(
                    MemoryRequest.allocation(
                        allocationId,
                        processId,
                        requestedBytes
                    )
                );

                // Track hypothetical successful allocations
                // independently of any specific allocator.
                liveSegments.add(
                    new LiveSegment(
                        allocationId,
                        processId,
                        0,
                        needed
                    )
                );

                liveBlocks += needed;

            } else {

                if (releasePattern == ReleasePattern.RANDOM) {

                    liveBlocks -= releaseRandom(
                        requests,
                        liveSegments,
                        rng
                    );

                } else {

                    liveBlocks -= releaseGrouped(
                        requests,
                        liveSegments,
                        requestCount,
                        rng
                    );
                }
            }
        }

        return requests;
    }

    // =========================================
    // GENERATE ALLOCATION SIZE
    // =========================================

    private long generateRequestSize(
            SplittableRandom rng) {

        return switch (sizeDistribution) {

            case SMALL -> generateSmallSize(rng);

            case LARGE -> generateLargeSize(rng);

            case MIXED -> {

                if (rng.nextDouble()
                        < LARGE_REQUEST_PROBABILITY) {

                    yield generateLargeSize(rng);
                }

                yield generateSmallSize(rng);
            }
        };
    }

    private long generateSmallSize(
            SplittableRandom rng) {

        long maximum = Math.min(
            SMALL_MAX_BYTES,
            config.getTotalBytes()
        );

        return rng.nextLong(maximum) + 1;
    }

    private long generateLargeSize(
            SplittableRandom rng) {

        long totalBytes = config.getTotalBytes();

        long minimum = Math.max(
            1L, totalBytes / 64
        );

        long maximum = Math.max(
            minimum, totalBytes / 16
        );

        return minimum
            + rng.nextLong(maximum - minimum + 1);
    }

    // =========================================
    // RANDOM RELEASE
    // =========================================

    private long releaseRandom(
            List<MemoryRequest> requests,
            List<LiveSegment> liveSegments,
            SplittableRandom rng) {

        int index = rng.nextInt(liveSegments.size());

        LiveSegment segment =
            liveSegments.get(index);

        removeAt(liveSegments, index);

        boolean partialRelease =
            segment.blockCount > 1
            && rng.nextDouble()
                < PARTIAL_RELEASE_PROBABILITY;

        int relativeOffset = 0;
        int releaseLength = segment.blockCount;

        if (partialRelease) {

            // Select a strictly smaller contiguous range.
            releaseLength =
                1 + rng.nextInt(segment.blockCount - 1);

            relativeOffset =
                rng.nextInt(
                    segment.blockCount - releaseLength + 1
                );
        }

        int absoluteOffset =
            segment.offset + relativeOffset;

        requests.add(
            MemoryRequest.deallocation(
                segment.allocationId,
                segment.processId,
                absoluteOffset,
                releaseLength
            )
        );

        // Preserve the portion before the released range.
        if (relativeOffset > 0) {

            liveSegments.add(
                new LiveSegment(
                    segment.allocationId,
                    segment.processId,
                    segment.offset,
                    relativeOffset
                )
            );
        }

        // Preserve the portion after the released range.
        int rightLength =
            segment.blockCount
            - relativeOffset
            - releaseLength;

        if (rightLength > 0) {

            liveSegments.add(
                new LiveSegment(
                    segment.allocationId,
                    segment.processId,
                    absoluteOffset + releaseLength,
                    rightLength
                )
            );
        }

        return releaseLength;
    }

    // =========================================
    // GROUPED RELEASE
    // =========================================

    private long releaseGrouped(
            List<MemoryRequest> requests,
            List<LiveSegment> liveSegments,
            int requestLimit,
            SplittableRandom rng) {

        // Identify processes with live allocations.
        boolean[] active =
            new boolean[config.getProcessCount() + 1];

        for (LiveSegment segment : liveSegments) {

            active[segment.processId] = true;
        }

        List<Integer> activeProcesses =
            new ArrayList<>();

        for (int p = 1;
                p <= config.getProcessCount(); p++) {

            if (active[p]) {

                activeProcesses.add(p);
            }
        }

        // Uniformly select an active process.
        int processId = activeProcesses.get(
            rng.nextInt(activeProcesses.size())
        );

        long releasedBlocks = 0;

        int i = 0;

        while (i < liveSegments.size()
                && requests.size() < requestLimit) {

            LiveSegment segment =
                liveSegments.get(i);

            if (segment.processId == processId) {

                requests.add(
                    MemoryRequest.deallocation(
                        segment.allocationId,
                        segment.processId,
                        segment.offset,
                        segment.blockCount
                    )
                );

                releasedBlocks += segment.blockCount;

                removeAt(liveSegments, i);

            } else {

                i++;
            }
        }

        return releasedBlocks;
    }

    // =========================================
    // EFFICIENT ARRAYLIST REMOVAL
    // =========================================

    private void removeAt(
            List<LiveSegment> segments,
            int index) {

        int last = segments.size() - 1;

        if (index != last) {

            segments.set(
                index,
                segments.get(last)
            );
        }

        segments.remove(last);
    }

    // =========================================
    // EXPORT WORKLOAD TO CSV
    // =========================================

    public void writeToCsv(
            List<MemoryRequest> requests,
            Path outputPath) throws IOException {

        Path parent = outputPath.getParent();

        if (parent != null) {

            Files.createDirectories(parent);
        }

        try (BufferedWriter writer =
                Files.newBufferedWriter(outputPath)) {

            writer.write(MemoryRequest.csvHeader());
            writer.newLine();

            for (MemoryRequest request : requests) {

                writer.write(request.toCsv());
                writer.newLine();
            }
        }
    }

    // =========================================
    // GENERATE AND EXPORT
    // =========================================

    public List<MemoryRequest> generateToCsv(
            int requestCount,
            Path outputPath) throws IOException {

        List<MemoryRequest> requests =
            generate(requestCount);

        writeToCsv(requests, outputPath);

        return requests;
    }

    // =========================================
    // WORKLOAD INFORMATION
    // =========================================

    public long getSeed() {
        return seed;
    }

    public SizeDistribution getSizeDistribution() {
        return sizeDistribution;
    }

    public ReleasePattern getReleasePattern() {
        return releasePattern;
    }

    public String getWorkloadName() {

        return sizeDistribution.name()
            + "_" + releasePattern.name();
    }
}
