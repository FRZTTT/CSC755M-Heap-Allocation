
package allocator;

import java.util.Arrays;

import model.Allocation;
import model.MemoryConfig;

public class NaiveAllocator implements HeapAllocator {

    private final MemoryConfig config;
    private final byte[] owners;

    private int freeBlocks;

    public NaiveAllocator(MemoryConfig config) {

        if (config.getProcessCount() > 127) {
            throw new IllegalArgumentException(
                "Byte array supports up to 127 process IDs."
            );
        }

        this.config = config;
        this.owners = new byte[config.getTotalBlocks()];
        this.freeBlocks = config.getTotalBlocks();
    }

    // ALLOCATION - ADDRESS-ORDERED FIRST FIT


    @Override
    public Allocation allocate(
            int processId, long requestedBytes) {

        // Validate the request.
        if (!config.isValidProcess(processId)
                || requestedBytes <= 0) {
            return null;
        }

        // Calculate the number of required blocks.
        long required = config.blocksNeeded(requestedBytes);

        if (required > config.getTotalBlocks()) {
            return null;
        }

        int needed = (int) required;
        int consecutiveFree = 0;

        // Scan memory from the beginning.
        for (int i = 0; i < owners.length; i++) {

            if (owners[i] == 0) {
                consecutiveFree++;
            } else {
                consecutiveFree = 0;
            }

            // A sufficiently large contiguous run is found.
            if (consecutiveFree == needed) {

                int startIndex = i - needed + 1;

                Arrays.fill(
                    owners,
                    startIndex,
                    startIndex + needed,
                    (byte) processId
                );

                freeBlocks -= needed;

                // Convert zero-based index to one-based block.
                return new Allocation(
                    startIndex + 1,
                    needed
                );
            }
        }

        // No suitable contiguous region exists.
        return null;
    }


    // DEALLOCATION - STRICT OWNERSHIP CHECK


    @Override
    public boolean deallocate(
            int processId,
            int startBlock,
            int blockCount) {

        // Validate process and memory range.
        if (!config.isValidProcess(processId)
                || !config.isValidRange(startBlock, blockCount)) {
            return false;
        }

        int startIndex = startBlock - 1;
        int endExclusive = startIndex + blockCount;

        // Verify ownership of every requested block.
        for (int i = startIndex; i < endExclusive; i++) {

            if (owners[i] != (byte) processId) {
                return false;
            }
        }

        // Release blocks only after full validation.
        Arrays.fill(
            owners,
            startIndex,
            endExclusive,
            (byte) 0
        );

        freeBlocks += blockCount;

        return true;
    }


    // ALGORITHM INFORMATION AND METRICS


    @Override
    public String getName() {
        return "Naive - Block Ownership Array";
    }

    @Override
    public MemoryConfig getConfig() {
        return config;
    }

    @Override
    public int getFreeBlocks() {
        return freeBlocks;
    }

    @Override
    public int getLargestFreeHole() {

        int largest = 0;
        int current = 0;

        for (byte owner : owners) {

            if (owner == 0) {
                current++;
                largest = Math.max(largest, current);
            } else {
                current = 0;
            }
        }

        return largest;
    }

    // DEBUGGING AND CORRECTNESS TESTING


    public int getOwner(int blockNumber) {

        if (!config.isValidRange(blockNumber, 1)) {
            throw new IllegalArgumentException(
                "Invalid block number."
            );
        }

        return owners[blockNumber - 1];
    }

    public void printMemory() {

        System.out.print("Memory: ");

        for (byte owner : owners) {

            if (owner == 0) {
                System.out.print(". ");
            } else {
                System.out.print(owner + " ");
            }
        }

        System.out.println();
    }
}
