
package app;

import allocator.TreapAllocator;
import model.Allocation;
import model.MemoryConfig;

public class OwnerAwareAllocatorDemo {

    public static void main(String[] args) {

        // Memory configuration from the paper.
        MemoryConfig config = new MemoryConfig(10, 4, 2);

        // true enables owner-aware placement.
        TreapAllocator allocator =
            new TreapAllocator(config, true, 42L);

        System.out.println("========================================");
        System.out.println("OWNER-AWARE FAST FIT PROJECT");
        System.out.println("========================================");

        System.out.println("Algorithm: " + allocator.getName());
        System.out.println("Total Blocks: " + config.getTotalBlocks());
        System.out.println("Block Size: " + config.getBlockSize() + " bytes");
        System.out.println("Processes: " + config.getProcessCount());
        System.out.println("Total Memory: " + config.getTotalBytes() + " bytes");

        System.out.println("\nINITIAL MEMORY");

        displayState(allocator);

        // Allocation requests.
        runAllocation(allocator, 1, 8);
        runAllocation(allocator, 2, 8);
        runAllocation(allocator, 1, 8);
        runAllocation(allocator, 2, 8);

        // Deallocate Process 1's allocations.
        runDeallocation(allocator, 1, 1, 2);
        runDeallocation(allocator, 1, 3, 2);

        // Record metrics before the final request.
        System.out.println("\n========================================");
        System.out.println("METRICS BEFORE FINAL ALLOCATION");
        System.out.println("========================================");

        displayMetrics(allocator);

        // Expected to succeed under owner-aware placement.
        runAllocation(allocator, 1, 12);

        // Final memory metrics.
        System.out.println("\n========================================");
        System.out.println("FINAL MEMORY METRICS");
        System.out.println("========================================");

        displayMetrics(allocator);

        displayState(allocator);

        System.out.println("\nFINAL OWNERSHIP TABLE");

        allocator.printOwnership();

        System.out.println("\nFINAL TREAP STRUCTURE");

        allocator.printTree();
    }

    // =========================================
    // EXECUTE ALLOCATION REQUEST
    // =========================================

    private static void runAllocation(
            TreapAllocator allocator,
            int processId,
            long requestedBytes) {

        System.out.println(
            "\nRequest: a(" + processId
            + ", " + requestedBytes + ")"
        );

        Allocation result = allocator.allocate(
            processId, requestedBytes
        );

        System.out.println(
            "Result: " + (result == null ? "NIL" : result)
        );

        displayState(allocator);
    }

    // =========================================
    // EXECUTE DEALLOCATION REQUEST
    // =========================================

    private static void runDeallocation(
            TreapAllocator allocator,
            int processId,
            int startBlock,
            int blockCount) {

        System.out.println(
            "\nRequest: d(" + processId
            + ", " + startBlock
            + ", " + blockCount + ")"
        );

        boolean result = allocator.deallocate(
            processId,
            startBlock,
            blockCount
        );

        System.out.println(
            "Result: " + (result ? "SUCCESS" : "FAILED")
        );

        displayState(allocator);
    }

    // =========================================
    // DISPLAY CURRENT MEMORY STATE
    // =========================================

    private static void displayState(
            TreapAllocator allocator) {

        allocator.printMemory();
        allocator.printHoles();
        allocator.printHomeBlocks();

        boolean valid = allocator.validateStructure();

        System.out.println(
            "Structure Validation: "
            + (valid ? "PASSED" : "FAILED")
        );

        if (!valid) {

            throw new IllegalStateException(
                "Treap structure is invalid."
            );
        }
    }

    // =========================================
    // DISPLAY MEMORY METRICS
    // =========================================

    private static void displayMetrics(
            TreapAllocator allocator) {

        System.out.println(
            "Total Free Blocks: "
            + allocator.getFreeBlocks()
        );

        System.out.println(
            "Largest Free Hole: "
            + allocator.getLargestFreeHole()
        );

        System.out.println(
            "Number of Holes: "
            + allocator.getHoleCount()
        );

        System.out.println(
            "Total Owned Blocks: "
            + allocator.getTotalOwnedBlocks()
        );

        System.out.printf(
            "External Fragmentation: %.4f%n",
            allocator.getExternalFragmentation()
        );

        System.out.printf(
            "External Fragmentation (%%): %.2f%%%n",
            allocator.getExternalFragmentation() * 100
        );
    }
}
