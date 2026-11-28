
package app;

import java.util.List;

import allocator.HeapAllocator;
import allocator.NaiveAllocator;
import allocator.HoleListAllocator;
import allocator.TreapAllocator;

import benchmark.MetricsTracker;
import benchmark.RequestReplayer;
import benchmark.WorkloadGenerator;

import benchmark.WorkloadGenerator.SizeDistribution;
import benchmark.WorkloadGenerator.ReleasePattern;

import model.MemoryConfig;
import model.MemoryRequest;

public class RequestReplayerDemo {

    private static int passed = 0;
    private static int failed = 0;

    private static final double EPSILON = 0.000001;

    public static void main(String[] args) {

        System.out.println("========================================");
        System.out.println("OWNER-AWARE FAST FIT");
        System.out.println("REQUEST REPLAYER INTEGRATION TESTING");
        System.out.println("========================================");

        // =====================================
        // WORKED EXAMPLE TESTS
        // =====================================

        System.out.println("\nWORKED EXAMPLE TESTS");

        runTest("R01 - Naive Worked Example", () -> {

            testWorkedExample(0, false);
        });

        runTest("R02 - Improved Worked Example", () -> {

            testWorkedExample(1, false);
        });

        runTest("R03 - Owner-Aware Worked Example", () -> {

            testWorkedExample(2, true);
        });

        runTest("R04 - Treap First Fit Worked Example", () -> {

            testWorkedExample(3, false);
        });

        // =====================================
        // SPECIAL INTEGRATION TESTS
        // =====================================

        System.out.println("\nSPECIAL INTEGRATION TESTS");

        runTest(
            "R05 - Failed Allocation and Skipped Release",
            RequestReplayerDemo::testSkippedDeallocation
        );

        runTest(
            "R06 - Partial Release and Internal Waste",
            RequestReplayerDemo::testPartialDeallocation
        );

        runTest(
            "R07 - Duplicate Allocation ID",
            RequestReplayerDemo::testDuplicateAllocation
        );

        runTest(
            "R08 - Duplicate Deallocation",
            RequestReplayerDemo::testDuplicateDeallocation
        );

        runTest(
            "R09 - Incorrect Process Ownership",
            RequestReplayerDemo::testIncorrectOwnership
        );

        runTest(
            "R10 - External Fragmentation Sampling",
            RequestReplayerDemo::testSamplingInterval
        );

        // =====================================
        // GENERATED WORKLOAD TESTS
        // =====================================

        System.out.println("\nGENERATED WORKLOAD TESTS");

        int testNumber = 11;

        for (SizeDistribution size :
                SizeDistribution.values()) {

            for (ReleasePattern pattern :
                    ReleasePattern.values()) {

                String testName =
                    "R" + testNumber
                    + " - "
                    + size.name()
                    + "_"
                    + pattern.name();

                runTest(
                    testName,
                    () -> testGeneratedWorkload(
                        size, pattern
                    )
                );

                testNumber++;
            }
        }

        // =====================================
        // FINAL TEST SUMMARY
        // =====================================

        System.out.println("\n========================================");
        System.out.println("FINAL REPLAYER TEST SUMMARY");
        System.out.println("========================================");

        System.out.println("Total Tests: " + (passed + failed));
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + failed);

        System.out.println(
            "Overall Result: "
            + (failed == 0
                ? "ALL REPLAYER TESTS PASSED"
                : "REPLAYER TESTS FAILED")
        );

        if (failed > 0) {

            throw new AssertionError(
                "One or more integration tests failed."
            );
        }
    }

    // =========================================
    // ALLOCATOR FACTORY
    // =========================================

    private static HeapAllocator createAllocator(
            int type,
            MemoryConfig config) {

        return switch (type) {

            case 0 -> new NaiveAllocator(config);

            case 1 -> new HoleListAllocator(config);

            case 2 -> new TreapAllocator(
                config, true, 42L
            );

            case 3 -> new TreapAllocator(
                config, false, 42L
            );

            default -> throw new IllegalArgumentException(
                "Unknown allocator type."
            );
        };
    }

    // =========================================
    // R01-R04: REPLAY THE WORKED EXAMPLE
    // =========================================

    private static void testWorkedExample(
            int type,
            boolean ownerAware) {

        MemoryConfig config =
            new MemoryConfig(10, 4, 2);

        HeapAllocator allocator =
            createAllocator(type, config);

        // Identical logical workload for all algorithms.
        List<MemoryRequest> requests = List.of(

            MemoryRequest.allocation(1, 1, 8),

            MemoryRequest.allocation(2, 2, 8),

            MemoryRequest.allocation(3, 1, 8),

            MemoryRequest.allocation(4, 2, 8),

            MemoryRequest.deallocation(1, 1, 0, 2),

            MemoryRequest.deallocation(3, 1, 0, 2),

            MemoryRequest.allocation(5, 1, 12)
        );

        // Sample fragmentation after every request.
        RequestReplayer replayer =
            new RequestReplayer(1);

        MetricsTracker metrics =
            replayer.replay(
                allocator, requests
            );

        check(
            metrics.getTotalRequests() == 7,
            "Expected seven logical requests."
        );

        check(
            metrics.getExecutedOperations() == 7,
            "Expected seven executed operations."
        );

        check(
            metrics.getAllocationAttempts() == 5,
            "Expected five allocation attempts."
        );

        check(
            metrics.getSuccessfulDeallocations() == 2,
            "Expected two successful releases."
        );

        check(
            metrics.getSkippedDeallocations() == 0,
            "No deallocation should be skipped."
        );

        check(
            metrics.getExternalSamples() == 8,
            "Expected eight external samples."
        );

        check(
            metrics.getInternalSamples() == 8,
            "Expected eight internal samples."
        );

        check(
            metrics.getOccupancySamples() == 8,
            "Expected eight occupancy samples."
        );

        check(
            metrics.getCurrentInternalWasteBytes() == 0,
            "All requests are exact block multiples."
        );

        if (ownerAware) {

            check(
                metrics.getSuccessfulAllocations() == 5,
                "Owner-aware should succeed five times."
            );

            check(
                metrics.getFailedAllocations() == 0,
                "Owner-aware should have no failed allocations."
            );

            checkClose(
                metrics.getAllocationSuccessRatePercent(),
                100.0
            );

            check(
                allocator.getFreeBlocks() == 3,
                "Expected three free blocks."
            );

            check(
                allocator.getLargestFreeHole() == 2,
                "Expected largest free hole of two."
            );

            checkClose(
                allocator.getExternalFragmentation(),
                1.0 - 2.0 / 3.0
            );

        } else {

            check(
                metrics.getSuccessfulAllocations() == 4,
                "First fit should succeed four times."
            );

            check(
                metrics.getFailedAllocations() == 1,
                "First fit should fail once."
            );

            checkClose(
                metrics.getAllocationSuccessRatePercent(),
                80.0
            );

            check(
                allocator.getFreeBlocks() == 6,
                "Expected six free blocks."
            );

            check(
                allocator.getLargestFreeHole() == 2,
                "Expected largest free hole of two."
            );

            checkClose(
                allocator.getExternalFragmentation(),
                1.0 - 2.0 / 6.0
            );
        }

        validateAllocator(allocator);

        check(
            metrics.validateCounters(),
            "Invalid metric counters."
        );

        printCompactSummary(
            allocator, metrics
        );
    }

    // =========================================
    // R05: FAILED ALLOCATION AND SKIPPED RELEASE
    // =========================================

    private static void testSkippedDeallocation() {

        MemoryConfig config =
            new MemoryConfig(10, 4, 2);

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            List<MemoryRequest> requests = List.of(

                // Fill the entire memory.
                MemoryRequest.allocation(1, 1, 40),

                // Must fail.
                MemoryRequest.allocation(2, 2, 8),

                // Partial release of failed allocation.
                MemoryRequest.deallocation(2, 2, 0, 1),

                // Release its remaining logical block.
                MemoryRequest.deallocation(2, 2, 1, 1),

                // Release the successful allocation.
                MemoryRequest.deallocation(1, 1, 0, 10)
            );

            RequestReplayer replayer =
                new RequestReplayer(1);

            MetricsTracker metrics =
                replayer.replay(
                    allocator, requests
                );

            check(
                metrics.getTotalRequests() == 5,
                "Expected five logical requests."
            );

            check(
                metrics.getExecutedOperations() == 3,
                "Expected three executed operations."
            );

            check(
                metrics.getSuccessfulAllocations() == 1,
                "Expected one successful allocation."
            );

            check(
                metrics.getFailedAllocations() == 1,
                "Expected one failed allocation."
            );

            check(
                metrics.getSuccessfulDeallocations() == 1,
                "Expected one successful release."
            );

            check(
                metrics.getSkippedDeallocations() == 2,
                "Expected two skipped releases."
            );

            check(
                allocator.getFreeBlocks() == 10,
                "All memory should be free."
            );

            check(
                metrics.validateCounters(),
                "Invalid metric counters."
            );

            validateAllocator(allocator);
        }
    }

    // =========================================
    // R06: PARTIAL DEALLOCATION AND WASTE
    // =========================================

    private static void testPartialDeallocation() {

        MemoryConfig config =
            new MemoryConfig(10, 32, 1);

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            List<MemoryRequest> requests = List.of(

                // Allocates three blocks.
                // Internal waste = 26 bytes.
                MemoryRequest.allocation(1, 1, 70),

                // Release the middle block.
                MemoryRequest.deallocation(1, 1, 1, 1),

                // Release the original last block.
                // This removes the rounding waste.
                MemoryRequest.deallocation(1, 1, 2, 1),

                // Release the original first block.
                MemoryRequest.deallocation(1, 1, 0, 1)
            );

            RequestReplayer replayer =
                new RequestReplayer(1);

            MetricsTracker metrics =
                replayer.replay(
                    allocator, requests
                );

            check(
                metrics.getTotalGeneratedWasteBytes() == 26,
                "Expected 26 bytes of generated waste."
            );

            check(
                metrics.getPeakInternalWasteBytes() == 26,
                "Expected peak waste of 26 bytes."
            );

            check(
                metrics.getCurrentInternalWasteBytes() == 0,
                "Expected zero remaining waste."
            );

            // Samples: 0, 26, 26, 0, 0.
            checkClose(
                metrics.getAverageInternalWasteBytes(),
                52.0 / 5.0
            );

            check(
                metrics.getSuccessfulDeallocations() == 3,
                "Expected three successful releases."
            );

            check(
                allocator.getFreeBlocks() == 10,
                "All memory should be free."
            );

            validateAllocator(allocator);
        }
    }

    // =========================================
    // R07: DUPLICATE ALLOCATION ID
    // =========================================

    private static void testDuplicateAllocation() {

        MemoryConfig config =
            new MemoryConfig(10, 4, 2);

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            List<MemoryRequest> requests = List.of(

                MemoryRequest.allocation(1, 1, 8),

                MemoryRequest.deallocation(1, 1, 0, 2),

                // Reusing a completed allocation ID.
                MemoryRequest.allocation(1, 2, 8)
            );

            expectRejection(
                allocator,
                requests,
                "Duplicate allocation ID"
            );
        }
    }

    // =========================================
    // R08: DUPLICATE DEALLOCATION
    // =========================================

    private static void testDuplicateDeallocation() {

        MemoryConfig config =
            new MemoryConfig(10, 4, 2);

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            List<MemoryRequest> requests = List.of(

                MemoryRequest.allocation(1, 1, 16),

                MemoryRequest.deallocation(1, 1, 1, 2),

                // Attempts to release an already freed block.
                MemoryRequest.deallocation(1, 1, 1, 1)
            );

            expectRejection(
                allocator,
                requests,
                "Invalid or duplicate release range"
            );
        }
    }

    // =========================================
    // R09: INCORRECT PROCESS OWNERSHIP
    // =========================================

    private static void testIncorrectOwnership() {

        MemoryConfig config =
            new MemoryConfig(10, 4, 2);

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            List<MemoryRequest> requests = List.of(

                MemoryRequest.allocation(1, 1, 8),

                // Process 2 attempts to release
                // Process 1's allocation.
                MemoryRequest.deallocation(1, 2, 0, 2)
            );

            expectRejection(
                allocator,
                requests,
                "Incorrect process for allocation ID"
            );
        }
    }

    // =========================================
    // R10: EXTERNAL FRAGMENTATION SAMPLING
    // =========================================

    private static void testSamplingInterval() {

        MemoryConfig config =
            new MemoryConfig(10, 4, 1);

        List<MemoryRequest> requests = List.of(

            MemoryRequest.allocation(1, 1, 4),

            MemoryRequest.allocation(2, 1, 4),

            MemoryRequest.deallocation(1, 1, 0, 1),

            MemoryRequest.allocation(3, 1, 4),

            MemoryRequest.deallocation(2, 1, 0, 1)
        );

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            RequestReplayer replayer =
                new RequestReplayer(2);

            MetricsTracker metrics =
                replayer.replay(
                    allocator, requests
                );

            // External samples:
            // Initial state, request 2,
            // request 4, and final request 5.

            check(
                metrics.getExternalSamples() == 4,
                "Expected four external samples."
            );

            check(
                metrics.getInternalSamples() == 6,
                "Expected six internal samples."
            );

            check(
                metrics.getOccupancySamples() == 6,
                "Expected six occupancy samples."
            );

            check(
                metrics.getTotalRequests() == 5,
                "Expected five logical requests."
            );

            validateAllocator(allocator);
        }
    }

    // =========================================
    // R11-R16: GENERATED WORKLOAD INTEGRATION
    // =========================================

    private static void testGeneratedWorkload(
            SizeDistribution size,
            ReleasePattern pattern) {

        MemoryConfig config =
            new MemoryConfig(1024, 32, 4);

        int requestCount = 10000;

        WorkloadGenerator generator =
            new WorkloadGenerator(
                config,
                size,
                pattern,
                2026L
            );

        // Generate once and replay the exact
        // same request list for all four algorithms.
        List<MemoryRequest> requests =
            generator.generate(requestCount);

        RequestReplayer replayer =
            new RequestReplayer(1000);

        MetricsTracker firstFitReference = null;

        int referenceFreeBlocks = -1;
        int referenceLargestHole = -1;

        for (int type = 0; type < 4; type++) {

            HeapAllocator allocator =
                createAllocator(type, config);

            MetricsTracker metrics =
                replayer.replay(
                    allocator, requests
                );

            check(
                metrics.getTotalRequests() == requestCount,
                "Incorrect logical request count."
            );

            check(
                metrics.validateCounters(),
                "Invalid metric counters."
            );

            check(
                metrics.getFailedDeallocations() == 0,
                "Unexpected failed physical deallocation."
            );

            check(
                metrics.getExternalSamples() == 11,
                "Expected eleven external samples."
            );

            check(
                metrics.getInternalSamples() == 10001,
                "Expected 10001 internal samples."
            );

            check(
                metrics.getOccupancySamples() == 10001,
                "Expected 10001 occupancy samples."
            );

            check(
                metrics.getPeakOccupancyPercent() <= 100.0,
                "Actual memory occupancy exceeded capacity."
            );

            check(
                metrics.getAllocationAttempts() > 0,
                "No allocation attempts recorded."
            );

            validateAllocator(allocator);

            // Verify equivalence of the three
            // first-fit configurations.
            if (type == 0) {

                firstFitReference = metrics;

                referenceFreeBlocks =
                    allocator.getFreeBlocks();

                referenceLargestHole =
                    allocator.getLargestFreeHole();

            } else if (type == 1 || type == 3) {

                compareFirstFitMetrics(
                    firstFitReference,
                    metrics
                );

                check(
                    allocator.getFreeBlocks()
                        == referenceFreeBlocks,
                    "Final free-block counts differ."
                );

                check(
                    allocator.getLargestFreeHole()
                        == referenceLargestHole,
                    "Final largest holes differ."
                );
            }

            printCompactSummary(
                allocator, metrics
            );
        }
    }

    // =========================================
    // COMPARE DETERMINISTIC FIRST-FIT METRICS
    // =========================================

    private static void compareFirstFitMetrics(
            MetricsTracker reference,
            MetricsTracker actual) {

        check(
            reference.getSuccessfulAllocations()
                == actual.getSuccessfulAllocations(),
            "First-fit successful allocation counts differ."
        );

        check(
            reference.getFailedAllocations()
                == actual.getFailedAllocations(),
            "First-fit failed allocation counts differ."
        );

        check(
            reference.getSuccessfulDeallocations()
                == actual.getSuccessfulDeallocations(),
            "First-fit successful release counts differ."
        );

        check(
            reference.getSkippedDeallocations()
                == actual.getSkippedDeallocations(),
            "First-fit skipped release counts differ."
        );

        checkClose(
            reference.getAverageExternalFragmentation(),
            actual.getAverageExternalFragmentation()
        );

        checkClose(
            reference.getAverageInternalWasteBytes(),
            actual.getAverageInternalWasteBytes()
        );

        checkClose(
            reference.getAverageOccupancy(),
            actual.getAverageOccupancy()
        );

        check(
            reference.getCurrentInternalWasteBytes()
                == actual.getCurrentInternalWasteBytes(),
            "First-fit final internal waste differs."
        );

        // Execution time and throughput are
        // intentionally not compared for equality.
    }

    // =========================================
    // EXPECT INVALID WORKLOAD REJECTION
    // =========================================

    private static void expectRejection(
            HeapAllocator allocator,
            List<MemoryRequest> requests,
            String expectedMessage) {

        RequestReplayer replayer =
            new RequestReplayer(1);

        boolean rejected = false;

        try {

            replayer.replay(
                allocator, requests
            );

        } catch (IllegalStateException e) {

            check(
                e.getMessage() != null
                && e.getMessage().contains(expectedMessage),
                "Unexpected rejection reason: "
                + e.getMessage()
            );

            rejected = true;
        }

        check(
            rejected,
            "Invalid workload was not rejected."
        );
    }

    // =========================================
    // VALIDATE ALLOCATOR STRUCTURE
    // =========================================

    private static void validateAllocator(
            HeapAllocator allocator) {

        if (allocator instanceof HoleListAllocator list) {

            check(
                list.validateStructure(),
                "Invalid hole-list structure."
            );

        } else if (allocator instanceof TreapAllocator treap) {

            check(
                treap.validateStructure(),
                "Invalid treap structure."
            );
        }

        check(
            allocator.getFreeBlocks() >= 0
            && allocator.getFreeBlocks()
                <= allocator.getConfig().getTotalBlocks(),
            "Invalid free-block count."
        );
    }

    // =========================================
    // DISPLAY COMPACT BENCHMARK SUMMARY
    // =========================================

    private static void printCompactSummary(
            HeapAllocator allocator,
            MetricsTracker metrics) {

        System.out.println(
            "\n       Algorithm: " + allocator.getName()
        );

        System.out.println(
            "       Logical Requests: "
            + metrics.getTotalRequests()
        );

        System.out.println(
            "       Executed Operations: "
            + metrics.getExecutedOperations()
        );

        System.out.println(
            "       Successful Allocations: "
            + metrics.getSuccessfulAllocations()
        );

        System.out.println(
            "       Failed Allocations: "
            + metrics.getFailedAllocations()
        );

        System.out.println(
            "       Successful Deallocations: "
            + metrics.getSuccessfulDeallocations()
        );

        System.out.println(
            "       Skipped Deallocations: "
            + metrics.getSkippedDeallocations()
        );

        System.out.printf(
            "       Allocation Success Rate: %.2f%%%n",
            metrics.getAllocationSuccessRatePercent()
        );

        System.out.printf(
            "       Average External Fragmentation: %.4f%%%n",
            metrics.getAverageExternalFragmentationPercent()
        );

        System.out.printf(
            "       Average Internal Waste: %.4f bytes%n",
            metrics.getAverageInternalWasteBytes()
        );

        System.out.printf(
            "       Average Occupancy: %.4f%%%n",
            metrics.getAverageOccupancyPercent()
        );

        System.out.printf(
            "       Peak Occupancy: %.4f%%%n",
            metrics.getPeakOccupancyPercent()
        );

        System.out.printf(
            "       Final External Fragmentation: %.4f%%%n",
            allocator.getExternalFragmentation() * 100
        );

        System.out.printf(
            "       Execution Time: %.6f seconds%n",
            metrics.getExecutionTimeSeconds()
        );

        System.out.printf(
            "       Request Throughput: %.2f ops/sec%n",
            metrics.getRequestThroughput()
        );
    }

    // =========================================
    // TEST RUNNER
    // =========================================

    private static void runTest(
            String name,
            Runnable test) {

        System.out.println(
            "\n----------------------------------------"
        );

        System.out.println("TEST: " + name);

        try {

            test.run();

            passed++;

            System.out.println("\n[PASS] " + name);

        } catch (AssertionError | RuntimeException e) {

            failed++;

            System.out.println("\n[FAIL] " + name);

            System.out.println(
                "       Reason: " + e.getMessage()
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
