
package test;

import java.util.Objects;
import java.util.Random;

import allocator.HeapAllocator;
import allocator.NaiveAllocator;
import allocator.HoleListAllocator;
import allocator.TreapAllocator;

import model.Allocation;
import model.MemoryConfig;

public class CorrectnessTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {

        System.out.println("========================================");
        System.out.println("OWNER-AWARE FAST FIT");
        System.out.println("AUTOMATED CORRECTNESS TESTING");
        System.out.println("========================================");

        // Test all four allocator configurations.
        for (int type = 0; type < 4; type++) {

            HeapAllocator sample = createAllocator(
                type, new MemoryConfig(10, 4, 1)
            );

            System.out.println("\n========================================");
            System.out.println(sample.getName());
            System.out.println("========================================");

            runCommonTests(type);
        }

        System.out.println("\n========================================");
        System.out.println("OWNER-AWARE SPECIFIC TESTS");
        System.out.println("========================================");

        runOwnerAwareTests();

        System.out.println("\n========================================");
        System.out.println("RANDOMIZED CORRECTNESS TESTS");
        System.out.println("========================================");

        runTest(
            "T19 - First Fit Equivalence",
            CorrectnessTest::testFirstFitEquivalence
        );

        runTest(
            "T20 - Owner-Aware Randomized Validation",
            CorrectnessTest::testOwnerAwareRandomized
        );

        // Final test summary.
        System.out.println("\n========================================");
        System.out.println("FINAL TEST SUMMARY");
        System.out.println("========================================");

        System.out.println("Total Tests: " + (passed + failed));
        System.out.println("Passed: " + passed);
        System.out.println("Failed: " + failed);

        System.out.println(
            "Overall Result: "
            + (failed == 0 ? "ALL TESTS PASSED" : "TESTS FAILED")
        );

        if (failed > 0) {
            throw new AssertionError(
                "One or more correctness tests failed."
            );
        }
    }

    // =========================================
    // ALLOCATOR FACTORY
    // =========================================

    private static HeapAllocator createAllocator(
            int type, MemoryConfig config) {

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

    private static HeapAllocator fresh(int type) {

        return createAllocator(
            type, new MemoryConfig(10, 4, 1)
        );
    }

    // =========================================
    // TEST EXECUTION UTILITIES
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
            System.out.println("       " + e.getMessage());
        }
    }

    private static void check(
            boolean condition, String message) {

        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void checkAllocation(
            Allocation actual,
            int expectedStart,
            int expectedLength) {

        Allocation expected = new Allocation(
            expectedStart, expectedLength
        );

        check(
            expected.equals(actual),
            "Expected " + expected + ", but received " + actual
        );
    }

    private static void validate(HeapAllocator allocator) {

        if (allocator instanceof HoleListAllocator list) {

            check(
                list.validateStructure(),
                "Invalid hole list structure."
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

    private static int getOwner(
            HeapAllocator allocator, int block) {

        if (allocator instanceof NaiveAllocator naive) {
            return naive.getOwner(block);
        }

        if (allocator instanceof HoleListAllocator list) {
            return list.getOwner(block);
        }

        if (allocator instanceof TreapAllocator treap) {
            return treap.getOwner(block);
        }

        throw new IllegalArgumentException(
            "Unsupported allocator."
        );
    }

    // =========================================
    // COMMON TESTS FOR ALL FOUR ALLOCATORS
    // =========================================

    private static void runCommonTests(int type) {

        // T01: Initial state.
        runTest("T01 - Initial State", () -> {

            HeapAllocator a = fresh(type);

            check(a.getFreeBlocks() == 10,
                "Initial free blocks must be 10.");

            check(a.getLargestFreeHole() == 10,
                "Initial largest hole must be 10.");

            check(a.getExternalFragmentation() == 0.0,
                "Initial fragmentation must be zero.");

            validate(a);
        });

        // T02: Basic allocation.
        runTest("T02 - Basic Allocation", () -> {

            HeapAllocator a = fresh(type);

            checkAllocation(a.allocate(1, 8), 1, 2);

            check(getOwner(a, 1) == 1,
                "Block 1 has incorrect owner.");

            check(getOwner(a, 2) == 1,
                "Block 2 has incorrect owner.");

            check(a.getFreeBlocks() == 8,
                "Expected 8 free blocks.");

            validate(a);
        });

        // T03: Non-multiple of block size.
        runTest("T03 - Block Rounding", () -> {

            HeapAllocator a = fresh(type);

            // 10 bytes require 3 blocks of 4 bytes.
            checkAllocation(a.allocate(1, 10), 1, 3);

            check(a.getFreeBlocks() == 7,
                "Expected 7 free blocks.");

            validate(a);
        });

        // T04: Exact fit.
        runTest("T04 - Exact Fit", () -> {

            HeapAllocator a = fresh(type);

            checkAllocation(a.allocate(1, 40), 1, 10);

            check(a.getFreeBlocks() == 0,
                "Memory should be completely allocated.");

            check(a.getLargestFreeHole() == 0,
                "No free hole should remain.");

            check(a.getExternalFragmentation() == 0.0,
                "Full memory uses the zero-fragmentation convention.");

            validate(a);
        });

        // T05: Insufficient memory.
        runTest("T05 - Insufficient Memory", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 40);

            check(a.allocate(1, 4) == null,
                "Allocation should return NIL.");

            check(a.allocate(1, 100) == null,
                "Oversized allocation should return NIL.");

            validate(a);
        });

        // T06: Invalid allocation.
        runTest("T06 - Invalid Allocation", () -> {

            HeapAllocator a = fresh(type);

            check(a.allocate(0, 8) == null,
                "Invalid process must be rejected.");

            check(a.allocate(2, 8) == null,
                "Out-of-range process must be rejected.");

            check(a.allocate(1, 0) == null,
                "Zero-byte request must be rejected.");

            check(a.allocate(1, -8) == null,
                "Negative-byte request must be rejected.");

            check(a.getFreeBlocks() == 10,
                "Invalid requests modified memory.");

            validate(a);
        });

        // T07: Valid deallocation.
        runTest("T07 - Valid Deallocation", () -> {

            HeapAllocator a = fresh(type);

            Allocation result = a.allocate(1, 8);

            check(a.deallocate(
                    1,
                    result.getStartBlock(),
                    result.getBlockCount()),
                "Valid deallocation failed.");

            check(a.getFreeBlocks() == 10,
                "All blocks should be free.");

            check(a.getLargestFreeHole() == 10,
                "Expected one complete free region.");

            validate(a);
        });

        // T08: Invalid ownership.
        runTest("T08 - Invalid Ownership", () -> {

            HeapAllocator a = createAllocator(
                type, new MemoryConfig(10, 4, 2)
            );

            Allocation first = a.allocate(1, 8);
            Allocation second = a.allocate(2, 8);

            check(!a.deallocate(
                    2, first.getStartBlock(), 2),
                "Process 2 released Process 1's memory.");

            check(!a.deallocate(
                    1, second.getStartBlock(), 2),
                "Process 1 released Process 2's memory.");

            check(a.getFreeBlocks() == 6,
                "Invalid deallocation changed memory.");

            for (int b = first.getStartBlock();
                    b <= first.getEndBlock(); b++) {

                check(getOwner(a, b) == 1,
                    "Process 1 ownership changed.");
            }

            for (int b = second.getStartBlock();
                    b <= second.getEndBlock(); b++) {

                check(getOwner(a, b) == 2,
                    "Process 2 ownership changed.");
            }

            validate(a);
        });

        // T09: Partial deallocation.
        runTest("T09 - Partial Deallocation", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 24); // Blocks 1-6.

            check(a.deallocate(1, 3, 2),
                "Partial deallocation failed.");

            int[] expected = {
                1, 1, 0, 0, 1, 1, 0, 0, 0, 0
            };

            for (int i = 0; i < expected.length; i++) {

                check(getOwner(a, i + 1) == expected[i],
                    "Incorrect owner at block " + (i + 1));
            }

            check(a.getFreeBlocks() == 6,
                "Expected 6 free blocks.");

            validate(a);
        });

        // T10: Deallocation spanning adjacent runs.
        runTest("T10 - Adjacent Ownership Runs", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 8); // Blocks 1-2.
            a.allocate(1, 8); // Blocks 3-4.

            check(a.deallocate(1, 2, 3),
                "Release across adjacent runs failed.");

            check(getOwner(a, 1) == 1,
                "Block 1 should remain allocated.");

            for (int b = 2; b <= 4; b++) {

                check(getOwner(a, b) == 0,
                    "Block " + b + " should be free.");
            }

            check(a.getFreeBlocks() == 9,
                "Expected 9 free blocks.");

            validate(a);
        });

        // T11: Coalescing on both sides.
        runTest("T11 - Coalescing", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 40);

            check(a.deallocate(1, 1, 2),
                "First release failed.");

            check(a.deallocate(1, 5, 2),
                "Second release failed.");

            check(a.deallocate(1, 3, 2),
                "Middle release failed.");

            check(a.getLargestFreeHole() == 6,
                "Adjacent holes were not merged.");

            check(a.getFreeBlocks() == 6,
                "Expected 6 free blocks.");

            check(a.getExternalFragmentation() == 0.0,
                "Expected one contiguous free region.");

            validate(a);
        });

        // T12: Double deallocation.
        runTest("T12 - Double Deallocation", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 8);

            check(a.deallocate(1, 1, 2),
                "First deallocation failed.");

            check(!a.deallocate(1, 1, 2),
                "Double deallocation was accepted.");

            check(a.getFreeBlocks() == 10,
                "Free blocks were counted twice.");

            validate(a);
        });

        // T13: Invalid ranges.
        runTest("T13 - Invalid Range", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 8);

            check(!a.deallocate(1, 0, 2),
                "Block zero was accepted.");

            check(!a.deallocate(1, 10, 2),
                "Out-of-bounds range was accepted.");

            check(!a.deallocate(1, 1, 0),
                "Zero-length range was accepted.");

            check(!a.deallocate(1, 1, -1),
                "Negative length was accepted.");

            check(!a.deallocate(1, 1, 3),
                "Range containing a free block was accepted.");

            check(a.getFreeBlocks() == 8,
                "Invalid deallocation changed memory.");

            check(getOwner(a, 1) == 1
                    && getOwner(a, 2) == 1,
                "Strict deallocation was violated.");

            validate(a);
        });

        // T14: External fragmentation.
        runTest("T14 - External Fragmentation", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 40);

            a.deallocate(1, 1, 2);
            a.deallocate(1, 5, 2);
            a.deallocate(1, 9, 2);

            check(a.getFreeBlocks() == 6,
                "Expected 6 free blocks.");

            check(a.getLargestFreeHole() == 2,
                "Expected largest hole of 2 blocks.");

            check(a.allocate(1, 12) == null,
                "Fragmented memory should return NIL.");

            double expected = 1.0 - 2.0 / 6.0;

            check(Math.abs(
                    a.getExternalFragmentation() - expected
                ) < 0.000001,
                "Incorrect fragmentation value.");

            validate(a);
        });

        // T15: Memory conservation.
        runTest("T15 - Memory Conservation", () -> {

            HeapAllocator a = fresh(type);

            a.allocate(1, 24);
            a.deallocate(1, 3, 2);

            int occupied = 0;

            for (int b = 1; b <= 10; b++) {

                if (getOwner(a, b) != 0) {
                    occupied++;
                }
            }

            check(occupied + a.getFreeBlocks() == 10,
                "Memory conservation failed.");

            validate(a);
        });
    }

    // =========================================
    // OWNER-AWARE SPECIFIC TESTS
    // =========================================

    private static void runOwnerAwareTests() {

        // T16: Owner-aware placement.
        runTest("T16 - Owner-Aware Placement", () -> {

            TreapAllocator a = new TreapAllocator(
                new MemoryConfig(10, 4, 2), true
            );

            check(a.getHomeBlock(1) == 1,
                "Incorrect Process 1 home.");

            check(a.getHomeBlock(2) == 6,
                "Incorrect Process 2 home.");

            checkAllocation(a.allocate(1, 8), 1, 2);
            checkAllocation(a.allocate(2, 8), 6, 2);
            checkAllocation(a.allocate(1, 8), 3, 2);
            checkAllocation(a.allocate(2, 8), 8, 2);

            validate(a);
        });

        // T17: First fit fallback.
        runTest("T17 - First Fit Fallback", () -> {

            TreapAllocator a = new TreapAllocator(
                new MemoryConfig(10, 4, 2), true
            );

            // Process 2 starts at block 6.
            checkAllocation(a.allocate(2, 16), 6, 4);

            // Its home is now block 10.
            check(a.getHomeBlock(2) == 10,
                "Expected home at block 10.");

            // Two blocks cannot fit from block 10.
            // The fallback should allocate blocks 1-2.
            checkAllocation(a.allocate(2, 8), 1, 2);

            validate(a);
        });

        // T18: Home block updates and wraparound.
        runTest("T18 - Home Block Updates", () -> {

            TreapAllocator a = new TreapAllocator(
                new MemoryConfig(10, 4, 1), true
            );

            a.allocate(1, 16);

            check(a.getHomeBlock(1) == 5,
                "Home did not advance.");

            a.deallocate(1, 2, 2);

            check(a.getHomeBlock(1) == 2,
                "Home did not move backward.");

            TreapAllocator b = new TreapAllocator(
                new MemoryConfig(10, 4, 1), true
            );

            b.allocate(1, 40);

            check(b.getHomeBlock(1) == 1,
                "Home did not wrap to block 1.");

            validate(a);
            validate(b);
        });
    }

    // =========================================
    // T19: RANDOMIZED FIRST FIT EQUIVALENCE
    // =========================================

    private static void testFirstFitEquivalence() {

        MemoryConfig config =
            new MemoryConfig(128, 4, 4);

        HeapAllocator naive =
            new NaiveAllocator(config);

        HeapAllocator improved =
            new HoleListAllocator(config);

        HeapAllocator control =
            new TreapAllocator(config, false, 42L);

        Random random = new Random(2026L);

        int operations = 10000;

        for (int i = 0; i < operations; i++) {

            int process = 1 + random.nextInt(4);

            if (random.nextBoolean()) {

                long bytes = 1 + random.nextInt(32);

                Allocation r1 = naive.allocate(
                    process, bytes
                );

                Allocation r2 = improved.allocate(
                    process, bytes
                );

                Allocation r3 = control.allocate(
                    process, bytes
                );

                check(Objects.equals(r1, r2),
                    "Naive and improved allocation differ at " + i);

                check(Objects.equals(r1, r3),
                    "Naive and control allocation differ at " + i);

            } else {

                int start = 1 + random.nextInt(128);
                int length = 1 + random.nextInt(8);

                boolean r1 = naive.deallocate(
                    process, start, length
                );

                boolean r2 = improved.deallocate(
                    process, start, length
                );

                boolean r3 = control.deallocate(
                    process, start, length
                );

                check(r1 == r2 && r1 == r3,
                    "Deallocation results differ at " + i);
            }

            for (int b = 1; b <= 128; b++) {

                int owner = getOwner(naive, b);

                check(owner == getOwner(improved, b),
                    "Improved memory differs at operation " + i);

                check(owner == getOwner(control, b),
                    "Control memory differs at operation " + i);
            }

            check(
                naive.getFreeBlocks()
                    == improved.getFreeBlocks()
                && naive.getFreeBlocks()
                    == control.getFreeBlocks(),
                "Free block counts differ."
            );

            check(
                naive.getLargestFreeHole()
                    == improved.getLargestFreeHole()
                && naive.getLargestFreeHole()
                    == control.getLargestFreeHole(),
                "Largest hole values differ."
            );

            validate(improved);
            validate(control);
        }

        System.out.println(
            "       Compared " + operations
            + " randomized operations."
        );
    }

    // =========================================
    // T20: INDEPENDENT OWNER-AWARE ARRAY MODEL
    // =========================================

    private static void testOwnerAwareRandomized() {

        int totalBlocks = 128;
        int processes = 4;

        MemoryConfig config =
            new MemoryConfig(totalBlocks, 4, processes);

        TreapAllocator allocator =
            new TreapAllocator(config, true, 42L);

        // Independent reference model.
        int[] owners = new int[totalBlocks];

        int[] homes = new int[processes + 1];

        for (int p = 1; p <= processes; p++) {

            homes[p] =
                1 + (p - 1) * (totalBlocks / processes);
        }

        Random random = new Random(2027L);

        int operations = 10000;

        for (int i = 0; i < operations; i++) {

            int process = 1 + random.nextInt(processes);

            if (random.nextBoolean()) {

                long bytes = 1 + random.nextInt(32);

                int needed =
                    (int) config.blocksNeeded(bytes);

                // Independent linear owner-aware search.
                int expectedStart = findReferenceFit(
                    owners, homes[process], needed
                );

                // Global First Fit fallback.
                if (expectedStart == -1) {

                    expectedStart = findReferenceFit(
                        owners, 1, needed
                    );
                }

                Allocation actual = allocator.allocate(
                    process, bytes
                );

                if (expectedStart == -1) {

                    check(actual == null,
                        "Expected NIL at operation " + i);

                } else {

                    checkAllocation(
                        actual, expectedStart, needed
                    );

                    for (int b = expectedStart;
                            b < expectedStart + needed; b++) {

                        owners[b - 1] = process;
                    }

                    int nextHome = expectedStart + needed;

                    homes[process] =
                        nextHome > totalBlocks
                        ? 1 : nextHome;
                }

            } else {

                int start =
                    1 + random.nextInt(totalBlocks);

                int length =
                    1 + random.nextInt(8);

                boolean valid =
                    start + length - 1 <= totalBlocks;

                if (valid) {

                    for (int b = start;
                            b < start + length; b++) {

                        if (owners[b - 1] != process) {

                            valid = false;
                            break;
                        }
                    }
                }

                boolean actual = allocator.deallocate(
                    process, start, length
                );

                check(actual == valid,
                    "Incorrect deallocation at operation " + i);

                if (valid) {

                    for (int b = start;
                            b < start + length; b++) {

                        owners[b - 1] = 0;
                    }

                    homes[process] = Math.min(
                        homes[process], start
                    );
                }
            }

            // Compare every block against the model.
            int free = 0;
            int largest = 0;
            int current = 0;

            for (int b = 1; b <= totalBlocks; b++) {

                check(
                    allocator.getOwner(b) == owners[b - 1],
                    "Owner mismatch at operation " + i
                    + ", block " + b
                );

                if (owners[b - 1] == 0) {

                    free++;
                    current++;
                    largest = Math.max(largest, current);

                } else {

                    current = 0;
                }
            }

            check(allocator.getFreeBlocks() == free,
                "Incorrect free block count.");

            check(allocator.getLargestFreeHole() == largest,
                "Incorrect largest hole.");

            for (int p = 1; p <= processes; p++) {

                check(
                    allocator.getHomeBlock(p) == homes[p],
                    "Incorrect home block."
                );
            }

            validate(allocator);
        }

        System.out.println(
            "       Validated " + operations
            + " randomized operations."
        );
    }

    // Independent reference search.
    private static int findReferenceFit(
            int[] owners, int start, int needed) {

        int consecutive = 0;

        for (int i = start - 1; i < owners.length; i++) {

            if (owners[i] == 0) {

                consecutive++;

                if (consecutive == needed) {

                    return i - needed + 2;
                }

            } else {

                consecutive = 0;
            }
        }

        return -1;
    }
}
