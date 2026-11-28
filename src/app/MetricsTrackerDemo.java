
package app;

import allocator.NaiveAllocator;

import benchmark.MetricsTracker;

import model.MemoryConfig;

public class MetricsTrackerDemo {

    private static int passed = 0;
    private static int failed = 0;

    private static final double EPSILON = 0.000001;

    public static void main(String[] args) {

        MemoryConfig config =
            new MemoryConfig(10, 32, 2);

        MetricsTracker metrics =
            new MetricsTracker(config);

        System.out.println("========================================");
        System.out.println("OWNER-AWARE FAST FIT");
        System.out.println("METRICS TRACKER TESTING");
        System.out.println("========================================");

        System.out.println(
            "Total Blocks: " + config.getTotalBlocks()
        );

        System.out.println(
            "Block Size: " + config.getBlockSize()
            + " bytes"
        );

        System.out.println(
            "Total Memory: " + config.getTotalBytes()
            + " bytes"
        );

        // =====================================
        // M01: INITIAL STATE
        // =====================================

        runTest("M01 - Initial State", () -> {

            check(metrics.getTotalRequests() == 0,
                "Initial request count must be zero.");

            check(metrics.getExecutedOperations() == 0,
                "Initial executed operations must be zero.");

            check(metrics.getCurrentInternalWasteBytes() == 0,
                "Initial internal waste must be zero.");

            checkClose(
                metrics.getRequestThroughput(), 0.0
            );

            checkClose(
                metrics.getAllocationSuccessRate(), 0.0
            );
        });

        // Include initial internal fragmentation.
        metrics.sampleInternalFragmentation();

        // =====================================
        // M02: SUCCESSFUL ALLOCATIONS
        // =====================================

        runTest("M02 - Successful Allocations", () -> {

            // 70 bytes require 3 blocks.
            // Waste = 96 - 70 = 26 bytes.
            metrics.recordSuccessfulAllocation(
                70, 3, 1000
            );

            metrics.sampleInternalFragmentation();

            // 50 bytes require 2 blocks.
            // Waste = 64 - 50 = 14 bytes.
            metrics.recordSuccessfulAllocation(
                50, 2, 2000
            );

            metrics.sampleInternalFragmentation();

            check(
                metrics.getSuccessfulAllocations() == 2,
                "Expected two successful allocations."
            );

            check(
                metrics.getAllocationAttempts() == 2,
                "Expected two allocation attempts."
            );

            check(
                metrics.getCurrentInternalWasteBytes() == 40,
                "Expected 40 bytes of internal waste."
            );
        });

        // =====================================
        // M03: FAILED ALLOCATION
        // =====================================

        runTest("M03 - Failed Allocation", () -> {

            metrics.recordFailedAllocation(1000);

            metrics.sampleInternalFragmentation();

            check(
                metrics.getFailedAllocations() == 1,
                "Expected one failed allocation."
            );

            check(
                metrics.getAllocationAttempts() == 3,
                "Expected three allocation attempts."
            );

            check(
                metrics.getCurrentInternalWasteBytes() == 40,
                "Failed allocation changed internal waste."
            );
        });

        // =====================================
        // M04: SUCCESSFUL DEALLOCATION
        // =====================================

        runTest("M04 - Successful Deallocation", () -> {

            // Release the original last block
            // of the second allocation.
            // This removes its 14 bytes of waste.
            metrics.recordSuccessfulDeallocation(
                14, 2000
            );

            metrics.sampleInternalFragmentation();

            check(
                metrics.getSuccessfulDeallocations() == 1,
                "Expected one successful deallocation."
            );

            check(
                metrics.getCurrentInternalWasteBytes() == 26,
                "Expected 26 bytes of remaining waste."
            );
        });

        // =====================================
        // M05: FAILED DEALLOCATION
        // =====================================

        runTest("M05 - Failed Deallocation", () -> {

            metrics.recordFailedDeallocation(1000);

            metrics.sampleInternalFragmentation();

            check(
                metrics.getFailedDeallocations() == 1,
                "Expected one failed deallocation."
            );

            check(
                metrics.getCurrentInternalWasteBytes() == 26,
                "Failed deallocation changed waste."
            );
        });

        // =====================================
        // M06: SKIPPED DEALLOCATION
        // =====================================

        runTest("M06 - Skipped Deallocation", () -> {

            long timeBefore =
                metrics.getTotalExecutionTimeNanos();

            metrics.recordSkippedDeallocation();

            metrics.sampleInternalFragmentation();

            check(
                metrics.getSkippedDeallocations() == 1,
                "Expected one skipped deallocation."
            );

            check(
                metrics.getTotalExecutionTimeNanos()
                    == timeBefore,
                "Skipped request changed execution time."
            );

            check(
                metrics.getTotalRequests() == 6,
                "Expected six logical requests."
            );

            check(
                metrics.getExecutedOperations() == 5,
                "Expected five executed operations."
            );
        });

        // =====================================
        // M07: EXECUTION TIME
        // =====================================

        runTest("M07 - Execution Time", () -> {

            check(
                metrics.getAllocationTimeNanos() == 4000,
                "Incorrect allocation execution time."
            );

            check(
                metrics.getDeallocationTimeNanos() == 3000,
                "Incorrect deallocation execution time."
            );

            check(
                metrics.getTotalExecutionTimeNanos() == 7000,
                "Incorrect total execution time."
            );

            checkClose(
                metrics.getExecutionTimeSeconds(),
                0.000007
            );

            checkClose(
                metrics.getExecutionTimeMillis(),
                0.007
            );
        });

        // =====================================
        // M08: REQUEST THROUGHPUT
        // =====================================

        runTest("M08 - Request Throughput", () -> {

            double expected =
                5.0 / 0.000007;

            checkClose(
                metrics.getRequestThroughput(),
                expected
            );
        });

        // =====================================
        // M09: ALLOCATION THROUGHPUT
        // =====================================

        runTest("M09 - Allocation Throughput", () -> {

            double expected =
                3.0 / 0.000004;

            checkClose(
                metrics.getAllocationThroughput(),
                expected
            );
        });

        // =====================================
        // M10: SUCCESSFUL ALLOCATION THROUGHPUT
        // =====================================

        runTest(
            "M10 - Successful Allocation Throughput",
            () -> {

                double expected =
                    2.0 / 0.000004;

                checkClose(
                    metrics.getSuccessfulAllocationThroughput(),
                    expected
                );
            }
        );

        // =====================================
        // M11: DEALLOCATION THROUGHPUT
        // =====================================

        runTest("M11 - Deallocation Throughput", () -> {

            double expected =
                2.0 / 0.000003;

            checkClose(
                metrics.getDeallocationThroughput(),
                expected
            );
        });

        // =====================================
        // M12: ALLOCATION SUCCESS RATE
        // =====================================

        runTest("M12 - Allocation Success Rate", () -> {

            checkClose(
                metrics.getAllocationSuccessRate(),
                2.0 / 3.0
            );

            checkClose(
                metrics.getAllocationSuccessRatePercent(),
                (2.0 / 3.0) * 100.0
            );
        });

        // =====================================
        // M13: INTERNAL FRAGMENTATION
        // =====================================

        runTest("M13 - Internal Fragmentation", () -> {

            check(
                metrics.getTotalGeneratedWasteBytes() == 40,
                "Expected 40 bytes of generated waste."
            );

            check(
                metrics.getPeakInternalWasteBytes() == 40,
                "Expected peak waste of 40 bytes."
            );

            check(
                metrics.getCurrentInternalWasteBytes() == 26,
                "Expected 26 bytes of remaining waste."
            );

            checkClose(
                metrics.getAverageWastePerAllocation(),
                20.0
            );
        });

        // =====================================
        // M14: PARTIAL DEALLOCATION
        // =====================================

        runTest("M14 - Partial Deallocation", () -> {

            // Release a block without rounding waste.
            metrics.recordSuccessfulDeallocation(
                0, 1000
            );

            metrics.sampleInternalFragmentation();

            check(
                metrics.getCurrentInternalWasteBytes() == 26,
                "Waste should remain when a non-last block is freed."
            );

            // Release the original last block.
            metrics.recordSuccessfulDeallocation(
                26, 1000
            );

            metrics.sampleInternalFragmentation();

            check(
                metrics.getCurrentInternalWasteBytes() == 0,
                "Waste should be removed with the original last block."
            );
        });

        // =====================================
        // M15: AVERAGE INTERNAL FRAGMENTATION
        // =====================================

        runTest("M15 - Average Internal Fragmentation", () -> {

            // Samples:
            // 0, 26, 40, 40, 26, 26, 26, 26, 0

            double expected =
                210.0 / 9.0;

            check(
                metrics.getInternalSamples() == 9,
                "Expected nine internal waste samples."
            );

            checkClose(
                metrics.getAverageInternalWasteBytes(),
                expected
            );
        });

        // =====================================
        // PREPARE ACTUAL MEMORY STATES
        // =====================================

        NaiveAllocator allocator =
            new NaiveAllocator(config);

        // Initial empty memory.
        metrics.sampleExternalFragmentation(allocator);
        metrics.sampleMemoryOccupancy(allocator);

        // Allocate all 10 blocks.
        allocator.allocate(1, 320);

        metrics.sampleExternalFragmentation(allocator);
        metrics.sampleMemoryOccupancy(allocator);

        // Create three separate free holes:
        // [1,2], [5,6], [9,10]
        allocator.deallocate(1, 1, 2);
        allocator.deallocate(1, 5, 2);
        allocator.deallocate(1, 9, 2);

        metrics.sampleExternalFragmentation(allocator);
        metrics.sampleMemoryOccupancy(allocator);

        // Release blocks 3-4.
        // Free holes become [1,6] and [9,10].
        allocator.deallocate(1, 3, 2);

        metrics.sampleExternalFragmentation(allocator);
        metrics.sampleMemoryOccupancy(allocator);

        // =====================================
        // M16: EXTERNAL FRAGMENTATION
        // =====================================

        runTest("M16 - External Fragmentation", () -> {

            double expectedAverage =
                (0.0 + 0.0
                + (1.0 - 2.0 / 6.0)
                + (1.0 - 6.0 / 8.0))
                / 4.0;

            check(
                metrics.getExternalSamples() == 4,
                "Expected four external fragmentation samples."
            );

            checkClose(
                metrics.getAverageExternalFragmentation(),
                expectedAverage
            );

            checkClose(
                metrics.getPeakSampledExternalFragmentation(),
                1.0 - 2.0 / 6.0
            );
        });

        // =====================================
        // M17: MEMORY OCCUPANCY
        // =====================================

        runTest("M17 - Memory Occupancy", () -> {

            // Occupancy samples:
            // 0%, 100%, 40%, 20%.

            double expected =
                (0.0 + 1.0 + 0.4 + 0.2) / 4.0;

            check(
                metrics.getOccupancySamples() == 4,
                "Expected four occupancy samples."
            );

            checkClose(
                metrics.getAverageOccupancy(),
                expected
            );

            checkClose(
                metrics.getPeakOccupancyPercent(),
                100.0
            );
        });

        // =====================================
        // M18: COUNTER CONSISTENCY
        // =====================================

        runTest("M18 - Counter Consistency", () -> {

            check(
                metrics.getTotalRequests() == 8,
                "Expected eight logical requests."
            );

            check(
                metrics.getExecutedOperations() == 7,
                "Expected seven executed operations."
            );

            check(
                metrics.getAllocationAttempts() == 3,
                "Expected three allocation attempts."
            );

            check(
                metrics.getDeallocationRequests() == 5,
                "Expected five deallocation requests."
            );

            check(
                metrics.getSuccessfulDeallocations() == 3,
                "Expected three successful deallocations."
            );

            check(
                metrics.getTotalExecutionTimeNanos() == 9000,
                "Expected 9000 nanoseconds."
            );

            check(
                metrics.validateCounters(),
                "Metric counters are inconsistent."
            );
        });

        // Display complete metric calculations.
        metrics.printSummary();

        // =====================================
        // FINAL TEST SUMMARY
        // =====================================

        System.out.println(
            "\n========================================"
        );

        System.out.println("FINAL METRICS TEST SUMMARY");

        System.out.println(
            "========================================"
        );

        System.out.println("Total Tests: " + (passed + failed));
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + failed);

        System.out.println(
            "Overall Result: "
            + (failed == 0
                ? "ALL METRICS TESTS PASSED"
                : "METRICS TESTS FAILED")
        );

        if (failed > 0) {

            throw new AssertionError(
                "One or more metrics tests failed."
            );
        }
    }

    // =========================================
    // TEST RUNNER
    // =========================================

    private static void runTest(
            String name, Runnable test) {

        try {

            test.run();

            passed++;

            System.out.println("[PASS] " + name);

        } catch (AssertionError | RuntimeException e) {

            failed++;

            System.out.println("[FAIL] " + name);

            System.out.println(
                "       " + e.getMessage()
            );
        }
    }

    // =========================================
    // ASSERT BOOLEAN CONDITION
    // =========================================

    private static void check(
            boolean condition,
            String message) {

        if (!condition) {

            throw new AssertionError(message);
        }
    }

    // =========================================
    // ASSERT DECIMAL VALUES
    // =========================================

    private static void checkClose(
            double actual,
            double expected) {

        if (!Double.isFinite(actual)
                || Math.abs(actual - expected) > EPSILON) {

            throw new AssertionError(
                "Expected " + expected
                + ", but received " + actual
            );
        }
    }
}
