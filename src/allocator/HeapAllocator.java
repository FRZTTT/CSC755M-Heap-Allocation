package allocator;

import model.Allocation;
import model.MemoryConfig;

public interface HeapAllocator {

    // Allocate contiguous memory blocks.
    // Returns null (NIL) if allocation fails.
    Allocation allocate(int processId, long requestedBytes);

    // Release blocks owned by the requesting process.
    // Returns false if the deallocation is invalid.
    boolean deallocate(int processId, int startBlock, int blockCount);

    // Return the name of the allocation algorithm.
    String getName();

    // Return the memory configuration.
    MemoryConfig getConfig();

    // Return the total number of free blocks.
    int getFreeBlocks();

    // Return the size of the largest contiguous free region.
    int getLargestFreeHole();

    // Return the external fragmentation ratio.
    default double getExternalFragmentation() {

        int totalFree = getFreeBlocks();

        if (totalFree == 0) {
            return 0.0;
        }

        return 1.0 - ((double) getLargestFreeHole() / totalFree);
    }
}
