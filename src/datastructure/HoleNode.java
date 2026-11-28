
package datastructure;

public class HoleNode {

    private int startBlock;
    private int length;

    private HoleNode previous;
    private HoleNode next;

    public HoleNode(int startBlock, int length) {

        if (startBlock <= 0 || length <= 0) {
            throw new IllegalArgumentException(
                "Hole start and length must be positive."
            );
        }

        if ((long) startBlock + length - 1 > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                "Hole exceeds supported block range."
            );
        }

        this.startBlock = startBlock;
        this.length = length;

        this.previous = null;
        this.next = null;
    }

    public int getStartBlock() {
        return startBlock;
    }

    public int getLength() {
        return length;
    }

    public int getEndBlock() {
        return startBlock + (length - 1);
    }

    public void setRange(int startBlock, int length) {

        if (startBlock <= 0 || length <= 0) {
            throw new IllegalArgumentException(
                "Hole start and length must be positive."
            );
        }

        if ((long) startBlock + length - 1 > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                "Hole exceeds supported block range."
            );
        }

        this.startBlock = startBlock;
        this.length = length;
    }

    public HoleNode getPrevious() {
        return previous;
    }

    public void setPrevious(HoleNode previous) {
        this.previous = previous;
    }

    public HoleNode getNext() {
        return next;
    }

    public void setNext(HoleNode next) {
        this.next = next;
    }

    @Override
    public String toString() {

        return "[" + startBlock
            + ", " + getEndBlock()
            + "] (Length: " + length + ")";
    }
}
