
package datastructure;

public class TreapNode {

    private final int startBlock;
    private final int length;
    private final long priority;

    private int maxLen;

    private TreapNode left;
    private TreapNode right;

    public TreapNode(
            int startBlock,
            int length,
            long priority) {

        if (startBlock <= 0 || length <= 0) {

            throw new IllegalArgumentException(
                "Hole start and length must be positive."
            );
        }

        if ((long) startBlock + length - 1
                > Integer.MAX_VALUE) {

            throw new IllegalArgumentException(
                "Hole exceeds supported block range."
            );
        }

        this.startBlock = startBlock;
        this.length = length;
        this.priority = priority;

        this.maxLen = length;

        this.left = null;
        this.right = null;
    }

    // =========================================
    // HOLE INFORMATION
    // =========================================

    public int getStartBlock() {
        return startBlock;
    }

    public int getLength() {
        return length;
    }

    public int getEndBlock() {
        return startBlock + (length - 1);
    }

    public long getPriority() {
        return priority;
    }

    public int getMaxLen() {
        return maxLen;
    }

    // =========================================
    // CHILD REFERENCES
    // =========================================

    public TreapNode getLeft() {
        return left;
    }

    public void setLeft(TreapNode left) {

        this.left = left;

        updateMaxLen();
    }

    public TreapNode getRight() {
        return right;
    }

    public void setRight(TreapNode right) {

        this.right = right;

        updateMaxLen();
    }

    // =========================================
    // SUBTREE AUGMENTATION
    // =========================================

    public void updateMaxLen() {

        int leftMax = left == null
            ? 0 : left.getMaxLen();

        int rightMax = right == null
            ? 0 : right.getMaxLen();

        maxLen = Math.max(
            length,
            Math.max(leftMax, rightMax)
        );
    }

    // =========================================
    // DEBUGGING
    // =========================================

    @Override
    public String toString() {

        return "[" + startBlock
            + ", " + getEndBlock()
            + "] (Length: " + length
            + ", Priority: " + priority
            + ", maxLen: " + maxLen + ")";
    }
}
