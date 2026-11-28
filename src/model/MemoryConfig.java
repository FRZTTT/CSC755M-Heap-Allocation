
package model;

public class MemoryConfig {

    private final int totalBlocks;
    private final int blockSize;
    private final int processCount;

    public MemoryConfig(int totalBlocks, int blockSize, int processCount) {

        if (totalBlocks <= 0) {
            throw new IllegalArgumentException(
                "Total blocks must be positive."
            );
        }

        if (blockSize <= 0) {
            throw new IllegalArgumentException(
                "Block size must be positive."
            );
        }

        if (processCount <= 0) {
            throw new IllegalArgumentException(
                "Process count must be positive."
            );
        }

        this.totalBlocks = totalBlocks;
        this.blockSize = blockSize;
        this.processCount = processCount;
    }

    public int getTotalBlocks() {
        return totalBlocks;
    }

    public int getBlockSize() {
        return blockSize;
    }

    public int getProcessCount() {
        return processCount;
    }

    public long getTotalBytes() {
        return (long) totalBlocks * blockSize;
    }

    public boolean isValidProcess(int processId) {
        return processId >= 1 && processId <= processCount;
    }

    public long blocksNeeded(long requestedBytes) {

        if (requestedBytes <= 0) {
            return 0;
        }

        return 1 + (requestedBytes - 1) / blockSize;
    }

    public boolean isValidRange(int startBlock, int blockCount) {

        return startBlock >= 1
            && blockCount > 0
            && (long) startBlock + blockCount - 1 <= totalBlocks;
    }
}
