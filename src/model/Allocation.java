
package model;

public class Allocation {

    private final int startBlock;
    private final int blockCount;

    public Allocation(int startBlock, int blockCount) {

        if (startBlock <= 0 || blockCount <= 0) {
            throw new IllegalArgumentException(
                "Start block and block count must be positive."
            );
        }

        if ((long) startBlock + blockCount - 1 > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                "End block exceeds the supported range."
            );
        }

        this.startBlock = startBlock;
        this.blockCount = blockCount;
    }

    public int getStartBlock() {
        return startBlock;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public int getEndBlock() {
        return startBlock + (blockCount - 1);
    }

    @Override
    public String toString() {
        return "(" + startBlock + ", " + blockCount + ")";
    }

    @Override
    public boolean equals(Object obj) {

        if (this == obj) {
            return true;
        }

        if (!(obj instanceof Allocation other)) {
            return false;
        }

        return startBlock == other.startBlock
            && blockCount == other.blockCount;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(startBlock, blockCount);
    }
}
