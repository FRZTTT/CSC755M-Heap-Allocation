
package app;

import java.io.IOException;
import java.io.BufferedReader;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.BitSet;

import benchmark.WorkloadGenerator;
import benchmark.WorkloadGenerator.SizeDistribution;
import benchmark.WorkloadGenerator.ReleasePattern;

import model.MemoryConfig;
import model.MemoryRequest;

public class WorkloadGeneratorDemo {

    private static final int REQUEST_COUNT = 10000;
    private static final long SEED = 2026L;

    // Tracks the remaining blocks of a logical allocation.
    private static class AllocationRecord {

        int processId;
        int totalBlocks;
        BitSet remaining;

        AllocationRecord(int processId, int totalBlocks) {

            this.processId = processId;
            this.totalBlocks = totalBlocks;

            this.remaining = new BitSet(totalBlocks);
            this.remaining.set(0, totalBlocks);
        }
    }

    public static void main(String[] args)
            throws IOException {

        MemoryConfig config =
            new MemoryConfig(1024, 32, 4);

        int passed = 0;
        int total = 0;

        System.out.println("========================================");
        System.out.println("OWNER-AWARE FAST FIT");
        System.out.println("WORKLOAD GENERATOR TESTING");
        System.out.println("========================================");

        System.out.println(
            "Total Blocks: " + config.getTotalBlocks()
        );

        System.out.println(
            "Block Size: " + config.getBlockSize()
            + " bytes"
        );

        System.out.println(
            "Processes: " + config.getProcessCount()
        );

        System.out.println(
            "Requests per Workload: " + REQUEST_COUNT
        );

        System.out.println("Random Seed: " + SEED);

        // Test all six workload configurations.
        for (SizeDistribution size :
                SizeDistribution.values()) {

            for (ReleasePattern pattern :
                    ReleasePattern.values()) {

                total++;

                WorkloadGenerator generator =
                    new WorkloadGenerator(
                        config,
                        size,
                        pattern,
                        SEED
                    );

                String workloadName =
                    generator.getWorkloadName();

                System.out.println(
                    "\n========================================"
                );

                System.out.println(
                    "WORKLOAD: " + workloadName
                );

                System.out.println(
                    "========================================"
                );

                try {

                    List<MemoryRequest> requests =
                        generator.generate(REQUEST_COUNT);

                    validateRequests(
                        requests, config
                    );

                    validateReproducibility(
                        generator, requests
                    );

                    Path outputPath = Path.of(
                        "data",
                        "requests",
                        workloadName + "_test.csv"
                    );

                    generator.writeToCsv(
                        requests, outputPath
                    );

                    validateCsv(
                        outputPath, requests
                    );

                    displayStatistics(
                        requests, config
                    );

                    System.out.println(
                        "Request Validation: PASSED"
                    );

                    System.out.println(
                        "Seed Reproducibility: PASSED"
                    );

                    System.out.println(
                        "CSV Export and Parsing: PASSED"
                    );

                    System.out.println(
                        "CSV File: " + outputPath
                    );

                    System.out.println(
                        "Overall Workload Result: PASSED"
                    );

                    passed++;

                } catch (RuntimeException
                        | AssertionError
                        | IOException e) {

                    System.out.println(
                        "Overall Workload Result: FAILED"
                    );

                    System.out.println(
                        "Reason: " + e.getMessage()
                    );
                }
            }
        }

        System.out.println(
            "\n========================================"
        );

        System.out.println("FINAL WORKLOAD TEST SUMMARY");

        System.out.println(
            "========================================"
        );

        System.out.println("Total Workloads: " + total);
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + (total - passed));

        System.out.println(
            "Overall Result: "
            + (passed == total
                ? "ALL WORKLOAD TESTS PASSED"
                : "WORKLOAD TESTS FAILED")
        );

        if (passed != total) {

            throw new AssertionError(
                "One or more workload tests failed."
            );
        }
    }

    // =========================================
    // VALIDATE GENERATED REQUESTS
    // =========================================

    private static void validateRequests(
            List<MemoryRequest> requests,
            MemoryConfig config) {

        check(
            requests.size() == REQUEST_COUNT,
            "Incorrect number of generated requests."
        );

        Map<Long, AllocationRecord> records =
            new HashMap<>();

        long expectedId = 1;

        for (MemoryRequest request : requests) {

            check(
                config.isValidProcess(
                    request.getProcessId()
                ),
                "Invalid process ID."
            );

            if (request.isAllocation()) {

                long id = request.getAllocationId();

                check(
                    id == expectedId,
                    "Allocation IDs are not sequential."
                );

                expectedId++;

                check(
                    !records.containsKey(id),
                    "Duplicate allocation ID."
                );

                long needed = config.blocksNeeded(
                    request.getRequestedBytes()
                );

                check(
                    needed > 0
                    && needed <= config.getTotalBlocks(),
                    "Invalid allocation size."
                );

                records.put(
                    id,
                    new AllocationRecord(
                        request.getProcessId(),
                        (int) needed
                    )
                );

            } else {

                AllocationRecord record =
                    records.get(
                        request.getAllocationId()
                    );

                check(
                    record != null,
                    "Deallocation references an unknown allocation."
                );

                check(
                    record.processId
                        == request.getProcessId(),
                    "Deallocation process does not match owner."
                );

                int offset = request.getOffset();
                int length = request.getBlockCount();

                long endExclusive =
                    (long) offset + length;

                check(
                    offset >= 0
                    && length > 0
                    && endExclusive <= record.totalBlocks,
                    "Invalid deallocation range."
                );

                // Every released block must still be live.
                int firstReleased =
                    record.remaining.nextClearBit(offset);

                check(
                    firstReleased >= endExclusive,
                    "Duplicate or overlapping deallocation."
                );

                // Mark the released blocks as no longer live.
                record.remaining.clear(
                    offset, (int) endExclusive
                );

                if (record.remaining.isEmpty()) {

                    records.remove(
                        request.getAllocationId()
                    );
                }
            }
        }
    }

    // =========================================
    // VALIDATE SEED REPRODUCIBILITY
    // =========================================

    private static void validateReproducibility(
            WorkloadGenerator generator,
            List<MemoryRequest> original) {

        List<MemoryRequest> repeated =
            generator.generate(REQUEST_COUNT);

        check(
            original.size() == repeated.size(),
            "Repeated workload size differs."
        );

        for (int i = 0; i < original.size(); i++) {

            check(
                original.get(i).toCsv().equals(
                    repeated.get(i).toCsv()
                ),
                "Workload differs at request " + i
            );
        }
    }

    // =========================================
    // VALIDATE CSV EXPORT AND PARSING
    // =========================================

    private static void validateCsv(
            Path path,
            List<MemoryRequest> original)
            throws IOException {

        try (BufferedReader reader =
                Files.newBufferedReader(path)) {

            String header = reader.readLine();

            check(
                MemoryRequest.csvHeader().equals(header),
                "Incorrect CSV header."
            );

            String line;
            int index = 0;

            while ((line = reader.readLine()) != null) {

                check(
                    index < original.size(),
                    "CSV contains extra requests."
                );

                MemoryRequest parsed =
                    MemoryRequest.fromCsv(line);

                check(
                    parsed.toCsv().equals(
                        original.get(index).toCsv()
                    ),
                    "CSV data mismatch at request " + index
                );

                index++;
            }

            check(
                index == original.size(),
                "CSV contains an incorrect request count."
            );
        }
    }

    // =========================================
    // DISPLAY WORKLOAD STATISTICS
    // =========================================

    private static void displayStatistics(
            List<MemoryRequest> requests,
            MemoryConfig config) {

        int allocations = 0;
        int deallocations = 0;

        int partialReleases = 0;

        long totalRequestedBytes = 0;

        long minimumBytes = Long.MAX_VALUE;
        long maximumBytes = 0;

        long liveBlocks = 0;
        long peakLiveBlocks = 0;

        double occupancySum = 0.0;

        Map<Long, Integer> originalSizes =
            new HashMap<>();

        for (MemoryRequest request : requests) {

            if (request.isAllocation()) {

                allocations++;

                long bytes =
                    request.getRequestedBytes();

                totalRequestedBytes += bytes;

                minimumBytes = Math.min(
                    minimumBytes, bytes
                );

                maximumBytes = Math.max(
                    maximumBytes, bytes
                );

                int blocks = (int)
                    config.blocksNeeded(bytes);

                originalSizes.put(
                    request.getAllocationId(),
                    blocks
                );

                liveBlocks += blocks;

            } else {

                deallocations++;

                int originalSize =
                    originalSizes.get(
                        request.getAllocationId()
                    );

                if (request.getOffset() != 0
                        || request.getBlockCount()
                            != originalSize) {

                    partialReleases++;
                }

                liveBlocks -= request.getBlockCount();
            }

            peakLiveBlocks = Math.max(
                peakLiveBlocks, liveBlocks
            );

            occupancySum +=
                (double) liveBlocks
                / config.getTotalBlocks();
        }

        double averageBytes =
            allocations == 0
            ? 0.0
            : (double) totalRequestedBytes / allocations;

        double averageOccupancy =
            occupancySum / (requests.size() + 1) * 100;

        double peakOccupancy =
            (double) peakLiveBlocks
            / config.getTotalBlocks() * 100;

        System.out.println(
            "Total Requests: " + requests.size()
        );

        System.out.println(
            "Allocation Requests: " + allocations
        );

        System.out.println(
            "Deallocation Requests: " + deallocations
        );

        System.out.println(
            "Partial-Range Releases: " + partialReleases
        );

        System.out.println(
            "Minimum Request Size: "
            + (allocations == 0 ? 0 : minimumBytes)
            + " bytes"
        );

        System.out.println(
            "Maximum Request Size: "
            + maximumBytes + " bytes"
        );

        System.out.printf(
            "Average Request Size: %.2f bytes%n",
            averageBytes
        );

        System.out.printf(
            "Average Hypothetical Occupancy: %.2f%%%n",
            averageOccupancy
        );

        System.out.printf(
            "Peak Hypothetical Occupancy: %.2f%%%n",
            peakOccupancy
        );
    }

    // =========================================
    // TEST ASSERTION
    // =========================================

    private static void check(
            boolean condition,
            String message) {

        if (!condition) {

            throw new AssertionError(message);
        }
    }
}
