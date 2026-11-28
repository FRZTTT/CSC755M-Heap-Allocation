
package app;

import allocator.HoleListAllocator;
import model.Allocation;
import model.MemoryConfig;

public class HoleListAllocatorDemo {

    public static void main(String[] args) {

        MemoryConfig config = new MemoryConfig(10, 4, 2);

        HoleListAllocator allocator =
            new HoleListAllocator(config);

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

        // Deallocation requests.
        runDeallocation(allocator, 1, 1, 2);
        runDeallocation(allocator, 1, 5, 2);

        // Expected to fail due to external fragmentation.
        runAllocation(allocator, 1, 12);

        System.out.println("\n========================================");
        System.out.println("FINAL MEMORY METRICS");
        System.out.println("========================================");

        System.out.println(
            "Total Free Blocks: " + allocator.getFreeBlocks()
        );

        System.out.println(
            "Largest Free Hole: " + allocator.getLargestFreeHole()
        );

        System.out.println(
            "Number of Holes: " + allocator.getHoleCount()
        );

        System.out.println(
            "Total Owned Blocks: " + allocator.getTotalOwnedBlocks()
        );

        System.out.printf(
            "External Fragmentation: %.4f%n",
            allocator.getExternalFragmentation()
        );

        System.out.printf(
            "External Fragmentation (%%): %.2f%%%n",
            allocator.getExternalFragmentation() * 100
        );

        displayState(allocator);

        System.out.println("\nFINAL OWNERSHIP TABLE");

        allocator.printOwnership();
    }

    // Execute an allocation request.
    private static void runAllocation(
            HoleListAllocator allocator,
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

    // Execute a deallocation request.
    private static void runDeallocation(
            HoleListAllocator allocator,
            int processId,
            int startBlock,
            int blockCount) {

        System.out.println(
            "\nRequest: d(" + processId
            + ", " + startBlock
            + ", " + blockCount + ")"
        );

        boolean result = allocator.deallocate(
            processId, startBlock, blockCount
        );

        System.out.println(
            "Result: " + (result ? "SUCCESS" : "FAILED")
        );

        displayState(allocator);
    }

    // Display memory and validate the hole list.
    private static void displayState(
            HoleListAllocator allocator) {

        allocator.printMemory();
        allocator.printHoles();

        boolean valid = allocator.validateStructure();

        System.out.println(
            "Structure Validation: "
            + (valid ? "PASSED" : "FAILED")
        );

        if (!valid) {
            throw new IllegalStateException(
                "Hole list structure is invalid."
            );
        }
    }
}
