
package benchmark;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import allocator.HeapAllocator;

import model.Allocation;
import model.MemoryConfig;
import model.MemoryRequest;

public class RequestReplayer {

    private final int externalSamplingInterval;

    // =========================================
    // LOGICAL ALLOCATION RECORD
    // =========================================

    private static class AllocationRecord {

        final int processId;
        final int startBlock;
        final int totalBlocks;

        final boolean successful;

        long remainingWasteBytes;

        // Key: original relative offset.
        // Value: number of remaining live blocks.
        final TreeMap<Integer, Integer> liveRanges;

        AllocationRecord(
                int processId,
                int startBlock,
                int totalBlocks,
                boolean successful,
                long wasteBytes) {

            this.processId = processId;
            this.startBlock = startBlock;
            this.totalBlocks = totalBlocks;
            this.successful = successful;

            this.remainingWasteBytes = wasteBytes;

            this.liveRanges = new TreeMap<>();

            // Initially, the entire logical range is live.
            this.liveRanges.put(0, totalBlocks);
        }

        // =====================================
        // VALIDATE A LOGICAL RELEASE RANGE
        // =====================================

        boolean containsRange(
                int offset,
                int blockCount) {

            if (offset < 0 || blockCount <= 0) {
                return false;
            }

            long endExclusive =
                (long) offset + blockCount;

            if (endExclusive > totalBlocks) {
                return false;
            }

            Map.Entry<Integer, Integer> range =
                liveRanges.floorEntry(offset);

            if (range == null) {
                return false;
            }

            long rangeEnd =
                (long) range.getKey()
                + range.getValue();

            return endExclusive <= rangeEnd;
        }

        // =====================================
        // REMOVE A RELEASED LOGICAL RANGE
        // =====================================

        void releaseRange(
                int offset,
                int blockCount) {

            if (!containsRange(offset, blockCount)) {

                throw new IllegalStateException(
                    "Invalid logical release range."
                );
            }

            Map.Entry<Integer, Integer> range =
                liveRanges.floorEntry(offset);

            int originalStart = range.getKey();

            int originalEnd =
                originalStart + range.getValue();

            int releaseEnd =
                offset + blockCount;

            liveRanges.remove(originalStart);

            // Preserve the left fragment.
            int leftLength =
                offset - originalStart;

            if (leftLength > 0) {

                liveRanges.put(
                    originalStart,
                    leftLength
                );
            }

            // Preserve the right fragment.
            int rightLength =
                originalEnd - releaseEnd;

            if (rightLength > 0) {

                liveRanges.put(
                    releaseEnd,
                    rightLength
                );
            }
        }

        boolean isCompletelyReleased() {

            return liveRanges.isEmpty();
        }
    }

    // =========================================
    // CONSTRUCTORS
    // =========================================

    public RequestReplayer(
            int externalSamplingInterval) {

        if (externalSamplingInterval <= 0) {

            throw new IllegalArgumentException(
                "Sampling interval must be positive."
            );
        }

        this.externalSamplingInterval =
            externalSamplingInterval;
    }

    // Default sampling interval.
    public RequestReplayer() {

        this(1000);
    }

    // =========================================
    // REPLAY COMPLETE WORKLOAD
    // =========================================

    public MetricsTracker replay(
            HeapAllocator allocator,
            List<MemoryRequest> requests) {

        if (allocator == null || requests == null) {

            throw new IllegalArgumentException(
                "Allocator and requests are required."
            );
        }

        MemoryConfig config =
            allocator.getConfig();

        // Every benchmark must begin with fresh memory.
        if (allocator.getFreeBlocks()
                != config.getTotalBlocks()) {

            throw new IllegalStateException(
                "Allocator must start with empty memory."
            );
        }

        MetricsTracker metrics =
            new MetricsTracker(config);

        // Tracks live logical allocation records.
        Map<Long, AllocationRecord> records =
            new HashMap<>();

        // Prevents reuse of allocation IDs.
        Set<Long> seenAllocationIds =
            new HashSet<>();

        // Sample the initial empty memory state.
        metrics.sampleInternalFragmentation();

        metrics.sampleExternalFragmentation(
            allocator
        );

        metrics.sampleMemoryOccupancy(
            allocator
        );

        int processed = 0;

        for (MemoryRequest request : requests) {

            if (request == null) {

                throw new IllegalArgumentException(
                    "Workload contains a null request."
                );
            }

            if (!config.isValidProcess(
                    request.getProcessId())) {

                throw new IllegalArgumentException(
                    "Invalid process ID in workload."
                );
            }

            if (request.isAllocation()) {

                executeAllocation(
                    allocator,
                    request,
                    records,
                    seenAllocationIds,
                    metrics
                );

            } else {

                executeDeallocation(
                    allocator,
                    request,
                    records,
                    metrics
                );
            }

            processed++;

            // Sample internal waste after every
            // logical request.
            metrics.sampleInternalFragmentation();

            // Sample actual memory occupancy.
            metrics.sampleMemoryOccupancy(
                allocator
            );

            // Use the same external fragmentation
            // sampling interval for every allocator.
            if (processed
                    % externalSamplingInterval == 0) {

                metrics.sampleExternalFragmentation(
                    allocator
                );
            }
        }

        // Include the final state if it was not
        // already sampled at the regular interval.
        if (processed
                % externalSamplingInterval != 0) {

            metrics.sampleExternalFragmentation(
                allocator
            );
        }

        // Verify metric counter consistency.
        if (!metrics.validateCounters()) {

            throw new IllegalStateException(
                "Benchmark metric counters are inconsistent."
            );
        }

        if (metrics.getTotalRequests()
                != requests.size()) {

            throw new IllegalStateException(
                "Not all logical requests were processed."
            );
        }

        return metrics;
    }

    // =========================================
    // EXECUTE ALLOCATION
    // =========================================

    private void executeAllocation(
            HeapAllocator allocator,
            MemoryRequest request,
            Map<Long, AllocationRecord> records,
            Set<Long> seenAllocationIds,
            MetricsTracker metrics) {

        long allocationId =
            request.getAllocationId();

        int processId =
            request.getProcessId();

        long requestedBytes =
            request.getRequestedBytes();

        MemoryConfig config =
            allocator.getConfig();

        // Allocation IDs must be globally unique
        // within the workload.
        if (!seenAllocationIds.add(allocationId)) {

            throw new IllegalStateException(
                "Duplicate allocation ID: "
                + allocationId
            );
        }

        long requiredBlocks =
            config.blocksNeeded(requestedBytes);

        // Logical offsets and block counts use int.
        if (requiredBlocks <= 0
                || requiredBlocks > Integer.MAX_VALUE) {

            throw new IllegalArgumentException(
                "Unsupported logical allocation size."
            );
        }

        int needed = (int) requiredBlocks;

        // =====================================
        // TIMED ALLOCATOR OPERATION
        // =====================================

        long startTime = System.nanoTime();

        Allocation result = allocator.allocate(
            processId,
            requestedBytes
        );

        long elapsedNanos =
            System.nanoTime() - startTime;

        // =====================================
        // UNTIMED METRIC AND ID TRACKING
        // =====================================

        if (result == null) {

            metrics.recordFailedAllocation(
                elapsedNanos
            );

            // Preserve a logical record even when
            // the physical allocation failed.
            records.put(
                allocationId,
                new AllocationRecord(
                    processId,
                    0,
                    needed,
                    false,
                    0
                )
            );

            return;
        }

        // Verify the returned allocation.
        if (result.getBlockCount() != needed
                || !config.isValidRange(
                    result.getStartBlock(),
                    result.getBlockCount())) {

            throw new IllegalStateException(
                "Allocator returned an invalid allocation."
            );
        }

        long allocatedBytes =
            (long) result.getBlockCount()
            * config.getBlockSize();

        long wasteBytes =
            allocatedBytes - requestedBytes;

        records.put(
            allocationId,
            new AllocationRecord(
                processId,
                result.getStartBlock(),
                result.getBlockCount(),
                true,
                wasteBytes
            )
        );

        metrics.recordSuccessfulAllocation(
            requestedBytes,
            result.getBlockCount(),
            elapsedNanos
        );
    }

    // =========================================
    // EXECUTE DEALLOCATION
    // =========================================

    private void executeDeallocation(
            HeapAllocator allocator,
            MemoryRequest request,
            Map<Long, AllocationRecord> records,
            MetricsTracker metrics) {

        long allocationId =
            request.getAllocationId();

        int processId =
            request.getProcessId();

        int offset =
            request.getOffset();

        int blockCount =
            request.getBlockCount();

        AllocationRecord record =
            records.get(allocationId);

        // Unknown or already fully released ID
        // indicates an invalid logical workload.
        if (record == null) {

            throw new IllegalStateException(
                "Unknown or released allocation ID: "
                + allocationId
            );
        }

        if (record.processId != processId) {

            throw new IllegalStateException(
                "Incorrect process for allocation ID: "
                + allocationId
            );
        }

        if (!record.containsRange(
                offset, blockCount)) {

            throw new IllegalStateException(
                "Invalid or duplicate release range for ID: "
                + allocationId
            );
        }

        // =====================================
        // HANDLE FAILED ORIGINAL ALLOCATION
        // =====================================

        if (!record.successful) {

            metrics.recordSkippedDeallocation();

            // Still update the logical lifetime
            // of this allocation.
            record.releaseRange(
                offset,
                blockCount
            );

            if (record.isCompletelyReleased()) {

                records.remove(allocationId);
            }

            return;
        }

        // =====================================
        // RESOLVE THE PHYSICAL ADDRESS
        // =====================================

        int physicalStart =
            Math.toIntExact(
                (long) record.startBlock + offset
            );

        if (!allocator.getConfig().isValidRange(
                physicalStart, blockCount)) {

            throw new IllegalStateException(
                "Resolved physical range is invalid."
            );
        }

        // =====================================
        // TIMED ALLOCATOR OPERATION
        // =====================================

        long startTime = System.nanoTime();

        boolean result = allocator.deallocate(
            processId,
            physicalStart,
            blockCount
        );

        long elapsedNanos =
            System.nanoTime() - startTime;

        // =====================================
        // HANDLE UNEXPECTED DEALLOCATION FAILURE
        // =====================================

        if (!result) {

            metrics.recordFailedDeallocation(
                elapsedNanos
            );

            // A valid logical release should succeed
            // if the original allocation succeeded.
            // Stop rather than produce misleading
            // benchmark results.
            throw new IllegalStateException(
                "Unexpected deallocation failure for ID: "
                + allocationId
            );
        }

        // =====================================
        // UPDATE INTERNAL FRAGMENTATION
        // =====================================

        long releasedWasteBytes = 0;

        int originalLastOffset =
            record.totalBlocks - 1;

        long releaseEnd =
            (long) offset + blockCount;

        // Remove rounding waste only if the
        // original last block is released.
        if (offset <= originalLastOffset
                && releaseEnd > originalLastOffset) {

            releasedWasteBytes =
                record.remainingWasteBytes;

            record.remainingWasteBytes = 0;
        }

        // Update remaining logical ranges.
        record.releaseRange(
            offset,
            blockCount
        );

        metrics.recordSuccessfulDeallocation(
            releasedWasteBytes,
            elapsedNanos
        );

        // Remove completed allocation records.
        if (record.isCompletelyReleased()) {

            records.remove(allocationId);
        }
    }

    // =========================================
    // GET SAMPLING INTERVAL
    // =========================================

    public int getExternalSamplingInterval() {

        return externalSamplingInterval;
    }
}
