
package benchmark;

import allocator.HeapAllocator;
import model.MemoryConfig;

public class MetricsTracker {

    private final MemoryConfig config;

    // =========================================
    // REQUEST COUNTERS
    // =========================================

    private long totalRequests;

    private long allocationAttempts;
    private long successfulAllocations;
    private long failedAllocations;

    private long deallocationRequests;
    private long successfulDeallocations;
    private long failedDeallocations;
    private long skippedDeallocations;

    // =========================================
    // EXECUTION TIME
    // =========================================

    private long allocationTimeNanos;
    private long deallocationTimeNanos;

    // =========================================
    // INTERNAL FRAGMENTATION
    // =========================================

    private long currentInternalWasteBytes;

    private long totalGeneratedWasteBytes;
    private long peakInternalWasteBytes;

    private double internalWasteSum;
    private long internalSamples;

    // =========================================
    // EXTERNAL FRAGMENTATION
    // =========================================

    private double externalFragmentationSum;
    private double peakSampledExternalFragmentation;

    private long externalSamples;

    // =========================================
    // MEMORY OCCUPANCY
    // =========================================

    private double occupancySum;
    private double peakOccupancy;

    private long occupancySamples;

    // =========================================
    // CONSTRUCTOR
    // =========================================

    public MetricsTracker(MemoryConfig config) {

        if (config == null) {

            throw new IllegalArgumentException(
                "Memory configuration cannot be null."
            );
        }

        this.config = config;
    }

    // =========================================
    // RECORD SUCCESSFUL ALLOCATION
    // =========================================

    public void recordSuccessfulAllocation(
            long requestedBytes,
            int allocatedBlocks,
            long elapsedNanos) {

        if (requestedBytes <= 0
                || allocatedBlocks <= 0
                || elapsedNanos < 0) {

            throw new IllegalArgumentException(
                "Invalid allocation metrics."
            );
        }

        long allocatedBytes =
            (long) allocatedBlocks
            * config.getBlockSize();

        long waste =
            allocatedBytes - requestedBytes;

        if (waste < 0
                || waste >= config.getBlockSize()) {

            throw new IllegalArgumentException(
                "Invalid internal fragmentation."
            );
        }

        totalRequests++;
        allocationAttempts++;
        successfulAllocations++;

        allocationTimeNanos += elapsedNanos;

        // Record rounding waste.
        currentInternalWasteBytes += waste;

        totalGeneratedWasteBytes += waste;

        peakInternalWasteBytes = Math.max(
            peakInternalWasteBytes,
            currentInternalWasteBytes
        );
    }

    // =========================================
    // RECORD FAILED ALLOCATION
    // =========================================

    public void recordFailedAllocation(
            long elapsedNanos) {

        validateElapsedTime(elapsedNanos);

        totalRequests++;
        allocationAttempts++;
        failedAllocations++;

        allocationTimeNanos += elapsedNanos;
    }

    // =========================================
    // RECORD SUCCESSFUL DEALLOCATION
    // =========================================

    public void recordSuccessfulDeallocation(
            long releasedWasteBytes,
            long elapsedNanos) {

        validateElapsedTime(elapsedNanos);

        if (releasedWasteBytes < 0
                || releasedWasteBytes
                    > currentInternalWasteBytes) {

            throw new IllegalArgumentException(
                "Invalid released internal waste."
            );
        }

        totalRequests++;
        deallocationRequests++;
        successfulDeallocations++;

        deallocationTimeNanos += elapsedNanos;

        // Remove rounding waste only when the
        // corresponding last block is released.
        currentInternalWasteBytes -=
            releasedWasteBytes;
    }

    // =========================================
    // RECORD FAILED DEALLOCATION
    // =========================================

    public void recordFailedDeallocation(
            long elapsedNanos) {

        validateElapsedTime(elapsedNanos);

        totalRequests++;
        deallocationRequests++;
        failedDeallocations++;

        deallocationTimeNanos += elapsedNanos;
    }

    // =========================================
    // RECORD SKIPPED DEALLOCATION
    // =========================================

    public void recordSkippedDeallocation() {

        totalRequests++;
        deallocationRequests++;
        skippedDeallocations++;

        // No allocator operation was executed.
        // Therefore, no execution time is added.
    }

    // =========================================
    // SAMPLE INTERNAL FRAGMENTATION
    // =========================================

    public void sampleInternalFragmentation() {

        internalWasteSum +=
            currentInternalWasteBytes;

        internalSamples++;
    }

    // =========================================
    // SAMPLE EXTERNAL FRAGMENTATION
    // =========================================

    public void sampleExternalFragmentation(
            HeapAllocator allocator) {

        double fragmentation =
            allocator.getExternalFragmentation();

        if (!Double.isFinite(fragmentation)
                || fragmentation < 0.0
                || fragmentation > 1.0) {

            throw new IllegalStateException(
                "Invalid external fragmentation value."
            );
        }

        externalFragmentationSum += fragmentation;

        externalSamples++;

        peakSampledExternalFragmentation = Math.max(
            peakSampledExternalFragmentation,
            fragmentation
        );
    }

    // =========================================
    // SAMPLE MEMORY OCCUPANCY
    // =========================================

    public void sampleMemoryOccupancy(
            HeapAllocator allocator) {

        long occupiedBlocks =
            (long) config.getTotalBlocks()
            - allocator.getFreeBlocks();

        double occupancy =
            (double) occupiedBlocks
            / config.getTotalBlocks();

        if (occupancy < 0.0 || occupancy > 1.0) {

            throw new IllegalStateException(
                "Invalid memory occupancy."
            );
        }

        occupancySum += occupancy;

        occupancySamples++;

        peakOccupancy = Math.max(
            peakOccupancy,
            occupancy
        );
    }

    // =========================================
    // VALIDATE EXECUTION TIME
    // =========================================

    private void validateElapsedTime(
            long elapsedNanos) {

        if (elapsedNanos < 0) {

            throw new IllegalArgumentException(
                "Execution time cannot be negative."
            );
        }
    }

    // =========================================
    // REQUEST COUNT GETTERS
    // =========================================

    public long getTotalRequests() {

        return totalRequests;
    }

    public long getAllocationAttempts() {

        return allocationAttempts;
    }

    public long getSuccessfulAllocations() {

        return successfulAllocations;
    }

    public long getFailedAllocations() {

        return failedAllocations;
    }

    public long getDeallocationRequests() {

        return deallocationRequests;
    }

    public long getSuccessfulDeallocations() {

        return successfulDeallocations;
    }

    public long getFailedDeallocations() {

        return failedDeallocations;
    }

    public long getSkippedDeallocations() {

        return skippedDeallocations;
    }

    public long getExecutedDeallocations() {

        return successfulDeallocations
            + failedDeallocations;
    }

    public long getExecutedOperations() {

        return allocationAttempts
            + getExecutedDeallocations();
    }

    // =========================================
    // EXECUTION TIME GETTERS
    // =========================================

    public long getAllocationTimeNanos() {

        return allocationTimeNanos;
    }

    public long getDeallocationTimeNanos() {

        return deallocationTimeNanos;
    }

    public long getTotalExecutionTimeNanos() {

        return allocationTimeNanos
            + deallocationTimeNanos;
    }

    public double getExecutionTimeSeconds() {

        return getTotalExecutionTimeNanos()
            / 1_000_000_000.0;
    }

    public double getExecutionTimeMillis() {

        return getTotalExecutionTimeNanos()
            / 1_000_000.0;
    }

    // =========================================
    // THROUGHPUT METRICS
    // =========================================

    public double getRequestThroughput() {

        double seconds = getExecutionTimeSeconds();

        return seconds == 0.0
            ? 0.0
            : getExecutedOperations() / seconds;
    }

    public double getAllocationThroughput() {

        double seconds =
            allocationTimeNanos / 1_000_000_000.0;

        return seconds == 0.0
            ? 0.0
            : allocationAttempts / seconds;
    }

    public double getSuccessfulAllocationThroughput() {

        double seconds =
            allocationTimeNanos / 1_000_000_000.0;

        return seconds == 0.0
            ? 0.0
            : successfulAllocations / seconds;
    }

    public double getDeallocationThroughput() {

        double seconds =
            deallocationTimeNanos / 1_000_000_000.0;

        return seconds == 0.0
            ? 0.0
            : getExecutedDeallocations() / seconds;
    }

    // =========================================
    // SUCCESS RATE
    // =========================================

    public double getAllocationSuccessRate() {

        return allocationAttempts == 0
            ? 0.0
            : (double) successfulAllocations
                / allocationAttempts;
    }

    public double getAllocationSuccessRatePercent() {

        return getAllocationSuccessRate() * 100.0;
    }

    // =========================================
    // INTERNAL FRAGMENTATION GETTERS
    // =========================================

    public long getCurrentInternalWasteBytes() {

        return currentInternalWasteBytes;
    }

    public long getTotalGeneratedWasteBytes() {

        return totalGeneratedWasteBytes;
    }

    public long getPeakInternalWasteBytes() {

        return peakInternalWasteBytes;
    }

    public long getInternalSamples() {

        return internalSamples;
    }

    public double getAverageInternalWasteBytes() {

        return internalSamples == 0
            ? 0.0
            : internalWasteSum / internalSamples;
    }

    // Average rounding waste produced by each
    // successful allocation.
    public double getAverageWastePerAllocation() {

        return successfulAllocations == 0
            ? 0.0
            : (double) totalGeneratedWasteBytes
                / successfulAllocations;
    }

    // =========================================
    // EXTERNAL FRAGMENTATION GETTERS
    // =========================================

    public long getExternalSamples() {

        return externalSamples;
    }

    public double getAverageExternalFragmentation() {

        return externalSamples == 0
            ? 0.0
            : externalFragmentationSum
                / externalSamples;
    }

    public double getAverageExternalFragmentationPercent() {

        return getAverageExternalFragmentation()
            * 100.0;
    }

    public double getPeakSampledExternalFragmentation() {

        return peakSampledExternalFragmentation;
    }

    public double getPeakSampledExternalFragmentationPercent() {

        return peakSampledExternalFragmentation
            * 100.0;
    }

    // =========================================
    // MEMORY OCCUPANCY GETTERS
    // =========================================

    public long getOccupancySamples() {

        return occupancySamples;
    }

    public double getAverageOccupancy() {

        return occupancySamples == 0
            ? 0.0
            : occupancySum / occupancySamples;
    }

    public double getAverageOccupancyPercent() {

        return getAverageOccupancy() * 100.0;
    }

    public double getPeakOccupancyPercent() {

        return peakOccupancy * 100.0;
    }

    // =========================================
    // VALIDATE METRIC COUNTERS
    // =========================================

    public boolean validateCounters() {

        boolean allocationValid =
            allocationAttempts
            == successfulAllocations
                + failedAllocations;

        boolean deallocationValid =
            deallocationRequests
            == successfulDeallocations
                + failedDeallocations
                + skippedDeallocations;

        boolean totalValid =
            totalRequests
            == allocationAttempts
                + deallocationRequests;

        boolean executionValid =
            totalRequests
            == getExecutedOperations()
                + skippedDeallocations;

        boolean wasteValid =
            currentInternalWasteBytes >= 0
            && currentInternalWasteBytes
                <= totalGeneratedWasteBytes;

        return allocationValid
            && deallocationValid
            && totalValid
            && executionValid
            && wasteValid;
    }

    // =========================================
    // DISPLAY METRICS
    // =========================================

    public void printSummary() {

        System.out.println(
            "\n========================================"
        );

        System.out.println("BENCHMARK METRICS SUMMARY");

        System.out.println(
            "========================================"
        );

        System.out.println("\nREQUEST COUNTERS");

        System.out.println(
            "Total Logical Requests: "
            + totalRequests
        );

        System.out.println(
            "Executed Operations: "
            + getExecutedOperations()
        );

        System.out.println(
            "Allocation Attempts: "
            + allocationAttempts
        );

        System.out.println(
            "Successful Allocations: "
            + successfulAllocations
        );

        System.out.println(
            "Failed Allocations: "
            + failedAllocations
        );

        System.out.println(
            "Deallocation Requests: "
            + deallocationRequests
        );

        System.out.println(
            "Successful Deallocations: "
            + successfulDeallocations
        );

        System.out.println(
            "Failed Deallocations: "
            + failedDeallocations
        );

        System.out.println(
            "Skipped Deallocations: "
            + skippedDeallocations
        );

        System.out.println("\nEXECUTION PERFORMANCE");

        System.out.printf(
            "Execution Time: %.6f seconds%n",
            getExecutionTimeSeconds()
        );

        System.out.printf(
            "Execution Time: %.4f milliseconds%n",
            getExecutionTimeMillis()
        );

        System.out.printf(
            "Request Throughput: %.2f ops/sec%n",
            getRequestThroughput()
        );

        System.out.printf(
            "Allocation Throughput: %.2f alloc/sec%n",
            getAllocationThroughput()
        );

        System.out.printf(
            "Successful Allocation Throughput: %.2f alloc/sec%n",
            getSuccessfulAllocationThroughput()
        );

        System.out.printf(
            "Deallocation Throughput: %.2f release/sec%n",
            getDeallocationThroughput()
        );

        System.out.printf(
            "Allocation Success Rate: %.2f%%%n",
            getAllocationSuccessRatePercent()
        );

        System.out.println("\nINTERNAL FRAGMENTATION");

        System.out.println(
            "Current Internal Waste: "
            + currentInternalWasteBytes + " bytes"
        );

        System.out.println(
            "Total Generated Waste: "
            + totalGeneratedWasteBytes + " bytes"
        );

        System.out.println(
            "Peak Internal Waste: "
            + peakInternalWasteBytes + " bytes"
        );

        System.out.printf(
            "Average Internal Waste: %.4f bytes%n",
            getAverageInternalWasteBytes()
        );

        System.out.printf(
            "Average Waste per Allocation: %.4f bytes%n",
            getAverageWastePerAllocation()
        );

        System.out.println(
            "Internal Fragmentation Samples: "
            + internalSamples
        );

        System.out.println("\nEXTERNAL FRAGMENTATION");

        System.out.printf(
            "Average External Fragmentation: %.4f%%%n",
            getAverageExternalFragmentationPercent()
        );

        System.out.printf(
            "Peak Sampled External Fragmentation: %.4f%%%n",
            getPeakSampledExternalFragmentationPercent()
        );

        System.out.println(
            "External Fragmentation Samples: "
            + externalSamples
        );

        System.out.println("\nMEMORY OCCUPANCY");

        System.out.printf(
            "Average Memory Occupancy: %.4f%%%n",
            getAverageOccupancyPercent()
        );

        System.out.printf(
            "Peak Memory Occupancy: %.4f%%%n",
            getPeakOccupancyPercent()
        );

        System.out.println(
            "Occupancy Samples: "
            + occupancySamples
        );

        System.out.println(
            "\nCounter Validation: "
            + (validateCounters() ? "PASSED" : "FAILED")
        );
    }
}
