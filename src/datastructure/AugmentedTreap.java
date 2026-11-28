
package datastructure;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

public class AugmentedTreap {

    private TreapNode root;
    private final SplittableRandom random;

    public AugmentedTreap(long seed) {

        this.root = null;
        this.random = new SplittableRandom(seed);
    }

    // =========================================
    // INSERTION
    // =========================================

    public void insert(int startBlock, int length) {

        TreapNode node = new TreapNode(
            startBlock,
            length,
            random.nextLong()
        );

        root = insert(root, node);
    }

    private TreapNode insert(
            TreapNode current, TreapNode node) {

        if (current == null) {
            return node;
        }

        if (node.getStartBlock() < current.getStartBlock()) {

            current.setLeft(
                insert(current.getLeft(), node)
            );

            if (current.getLeft().getPriority()
                    > current.getPriority()) {

                current = rotateRight(current);
            }

        } else if (node.getStartBlock()
                > current.getStartBlock()) {

            current.setRight(
                insert(current.getRight(), node)
            );

            if (current.getRight().getPriority()
                    > current.getPriority()) {

                current = rotateLeft(current);
            }

        } else {

            throw new IllegalStateException(
                "Duplicate hole start address."
            );
        }

        current.updateMaxLen();

        return current;
    }

    // =========================================
    // TREE ROTATIONS
    // =========================================

    private TreapNode rotateRight(TreapNode node) {

        TreapNode newRoot = node.getLeft();

        node.setLeft(newRoot.getRight());

        newRoot.setRight(node);

        node.updateMaxLen();
        newRoot.updateMaxLen();

        return newRoot;
    }

    private TreapNode rotateLeft(TreapNode node) {

        TreapNode newRoot = node.getRight();

        node.setRight(newRoot.getLeft());

        newRoot.setLeft(node);

        node.updateMaxLen();
        newRoot.updateMaxLen();

        return newRoot;
    }

    // =========================================
    // DELETION
    // =========================================

    public void delete(int startBlock) {

        root = delete(root, startBlock);
    }

    private TreapNode delete(
            TreapNode current, int startBlock) {

        if (current == null) {
            return null;
        }

        if (startBlock < current.getStartBlock()) {

            current.setLeft(
                delete(current.getLeft(), startBlock)
            );

        } else if (startBlock > current.getStartBlock()) {

            current.setRight(
                delete(current.getRight(), startBlock)
            );

        } else {

            return merge(
                current.getLeft(),
                current.getRight()
            );
        }

        current.updateMaxLen();

        return current;
    }

    // Merge two treaps whose keys are ordered.
    private TreapNode merge(
            TreapNode left, TreapNode right) {

        if (left == null) {
            return right;
        }

        if (right == null) {
            return left;
        }

        if (left.getPriority() >= right.getPriority()) {

            left.setRight(
                merge(left.getRight(), right)
            );

            left.updateMaxLen();

            return left;

        } else {

            right.setLeft(
                merge(left, right.getLeft())
            );

            right.updateMaxLen();

            return right;
        }
    }

    // =========================================
    // SEARCH 1: LEFTMOST FIT
    // =========================================

    public TreapNode findFirstFit(int needed) {

        if (needed <= 0) {
            return null;
        }

        return findFirstFit(root, needed);
    }

    private TreapNode findFirstFit(
            TreapNode current, int needed) {

        if (current == null
                || current.getMaxLen() < needed) {

            return null;
        }

        TreapNode left = current.getLeft();

        // Prefer the earliest fitting hole.
        if (left != null
                && left.getMaxLen() >= needed) {

            return findFirstFit(left, needed);
        }

        // Check the current hole.
        if (current.getLength() >= needed) {

            return current;
        }

        // Search the right subtree.
        return findFirstFit(
            current.getRight(), needed
        );
    }

    // =========================================
    // SEARCH 2: HOLE CONTAINING A BLOCK
    // =========================================

    public TreapNode findContaining(int blockNumber) {

        TreapNode candidate = floor(blockNumber);

        if (candidate != null
                && blockNumber <= candidate.getEndBlock()) {

            return candidate;
        }

        return null;
    }

    // =========================================
    // SEARCH 3: FIRST FIT AT OR AFTER A BLOCK
    // =========================================

    public TreapNode findFirstFitAtOrAfter(
            int minimumStart, int needed) {

        if (needed <= 0) {
            return null;
        }

        return findFirstFitAtOrAfter(
            root, minimumStart, needed
        );
    }

    private TreapNode findFirstFitAtOrAfter(
            TreapNode current,
            int minimumStart,
            int needed) {

        // Skip subtrees without a sufficiently large hole.
        if (current == null
                || current.getMaxLen() < needed) {

            return null;
        }

        // Ignore addresses before minimumStart.
        if (current.getStartBlock() < minimumStart) {

            return findFirstFitAtOrAfter(
                current.getRight(),
                minimumStart,
                needed
            );
        }

        // Search earlier eligible addresses first.
        TreapNode candidate = findFirstFitAtOrAfter(
            current.getLeft(),
            minimumStart,
            needed
        );

        if (candidate != null) {

            return candidate;
        }

        // Check the current hole.
        if (current.getLength() >= needed) {

            return current;
        }

        // Every node in the right subtree is eligible
        // by address, so use ordinary first fit.
        return findFirstFit(
            current.getRight(), needed
        );
    }

    // =========================================
    // PREDECESSOR AND SUCCESSOR SEARCHES
    // =========================================

    // Largest starting address <= blockNumber.
    public TreapNode floor(int blockNumber) {

        TreapNode current = root;
        TreapNode result = null;

        while (current != null) {

            if (current.getStartBlock() <= blockNumber) {

                result = current;
                current = current.getRight();

            } else {

                current = current.getLeft();
            }
        }

        return result;
    }

    // Smallest starting address >= blockNumber.
    public TreapNode ceiling(int blockNumber) {

        TreapNode current = root;
        TreapNode result = null;

        while (current != null) {

            if (current.getStartBlock() >= blockNumber) {

                result = current;
                current = current.getLeft();

            } else {

                current = current.getRight();
            }
        }

        return result;
    }

    // =========================================
    // METRICS
    // =========================================

    public int getLargestHole() {

        return root == null
            ? 0 : root.getMaxLen();
    }

    public int getHoleCount() {

        return countNodes(root);
    }

    private int countNodes(TreapNode node) {

        if (node == null) {
            return 0;
        }

        return 1
            + countNodes(node.getLeft())
            + countNodes(node.getRight());
    }

    public long getTotalFreeBlocks() {

        return countFreeBlocks(root);
    }

    private long countFreeBlocks(TreapNode node) {

        if (node == null) {
            return 0;
        }

        return (long) node.getLength()
            + countFreeBlocks(node.getLeft())
            + countFreeBlocks(node.getRight());
    }

    // =========================================
    // IN-ORDER TRAVERSAL
    // =========================================

    public List<TreapNode> getHolesInOrder() {

        List<TreapNode> holes = new ArrayList<>();

        collectInOrder(root, holes);

        return holes;
    }

    private void collectInOrder(
            TreapNode current,
            List<TreapNode> holes) {

        if (current == null) {
            return;
        }

        collectInOrder(current.getLeft(), holes);

        holes.add(current);

        collectInOrder(current.getRight(), holes);
    }

    // =========================================
    // STRUCTURE VALIDATION
    // =========================================

    public boolean validateStructure() {

        // Check BST, heap and augmentation properties.
        if (!validateNode(
                root,
                Long.MIN_VALUE,
                Long.MAX_VALUE)) {

            return false;
        }

        // Check that free holes are non-overlapping
        // and non-adjacent.
        List<TreapNode> holes = getHolesInOrder();

        for (int i = 1; i < holes.size(); i++) {

            TreapNode previous = holes.get(i - 1);
            TreapNode current = holes.get(i);

            if ((long) previous.getEndBlock() + 1
                    >= current.getStartBlock()) {

                return false;
            }
        }

        return true;
    }

    private boolean validateNode(
            TreapNode node,
            long minimumKey,
            long maximumKey) {

        if (node == null) {

            return true;
        }

        int key = node.getStartBlock();

        // Validate binary search tree property.
        if (key <= minimumKey || key >= maximumKey) {

            return false;
        }

        TreapNode left = node.getLeft();
        TreapNode right = node.getRight();

        // Validate heap property.
        if (left != null
                && left.getPriority() > node.getPriority()) {

            return false;
        }

        if (right != null
                && right.getPriority() > node.getPriority()) {

            return false;
        }

        // Validate maxLen augmentation.
        int expectedMax = Math.max(
            node.getLength(),
            Math.max(
                left == null ? 0 : left.getMaxLen(),
                right == null ? 0 : right.getMaxLen()
            )
        );

        if (node.getMaxLen() != expectedMax) {

            return false;
        }

        return validateNode(left, minimumKey, key)
            && validateNode(right, key, maximumKey);
    }

    // =========================================
    // DEBUGGING
    // =========================================

    public void printHoles() {

        List<TreapNode> holes = getHolesInOrder();

        System.out.print("Free Holes: ");

        if (holes.isEmpty()) {

            System.out.println("NONE");
            return;
        }

        for (int i = 0; i < holes.size(); i++) {

            TreapNode hole = holes.get(i);

            System.out.print(
                "[" + hole.getStartBlock()
                + ", " + hole.getEndBlock()
                + "] (Length: " + hole.getLength() + ")"
            );

            if (i < holes.size() - 1) {

                System.out.print(" | ");
            }
        }

        System.out.println();
    }

    public void printTree() {

        System.out.println("AUGMENTED TREAP");

        if (root == null) {

            System.out.println("EMPTY");
            return;
        }

        printTree(root, "", "ROOT");
    }

    private void printTree(
            TreapNode node,
            String indentation,
            String label) {

        if (node == null) {

            return;
        }

        System.out.println(
            indentation + label + ": " + node
        );

        printTree(
            node.getLeft(),
            indentation + "    ",
            "L"
        );

        printTree(
            node.getRight(),
            indentation + "    ",
            "R"
        );
    }
}
