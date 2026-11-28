
package allocator;

import datastructure.HoleNode;
import datastructure.OwnershipTable;
import model.Allocation;
import model.MemoryConfig;

public class HoleListAllocator implements HeapAllocator {

    private final MemoryConfig config;
    private final OwnershipTable ownership;

    private HoleNode head;
    private int freeBlocks;

    public HoleListAllocator(MemoryConfig config) {

        this.config = config;
        this.ownership = new OwnershipTable(config);

        // Initially, the entire memory is one free hole.
        this.head = new HoleNode(
            1, config.getTotalBlocks()
        );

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

        long required = config.blocksNeeded(requestedBytes);

        if (required > config.getTotalBlocks()) {
            return null;
        }

        int needed = (int) required;

        HoleNode current = head;

        // Search for the first sufficiently large hole.
        while (current != null) {

            if (current.getLength() >= needed) {

                int startBlock = current.getStartBlock();

                // Record ownership of the allocated blocks.
                ownership.recordAllocation(
                    processId, startBlock, needed
                );

                if (current.getLength() == needed) {

                    // Exact fit: remove the entire hole.
                    removeHole(current);

                } else {

                    // Partial fit: shrink the existing hole.
                    current.setRange(
                        startBlock + needed,
                        current.getLength() - needed
                    );
                }

                freeBlocks -= needed;

                return new Allocation(
                    startBlock, needed
                );
            }

            current = current.getNext();
        }

        // No suitable contiguous hole exists.
        return null;
    }

  
    // DEALLOCATION - STRICT OWNERSHIP CHECK
  

    @Override
    public boolean deallocate(
            int processId,
            int startBlock,
            int blockCount) {

        // Validate and release ownership.
        if (!ownership.releaseRange(
                processId, startBlock, blockCount)) {
            return false;
        }

        // Insert the released range into the hole list.
        HoleNode released = new HoleNode(
            startBlock, blockCount
        );

        insertHole(released);

        // Merge neighboring holes when possible.
        coalesce(released);

        freeBlocks += blockCount;

        return true;
    }

    // =========================================
    // REMOVE A HOLE FROM THE LINKED LIST
    // =========================================

    private void removeHole(HoleNode node) {

        HoleNode previous = node.getPrevious();
        HoleNode next = node.getNext();

        if (previous != null) {
            previous.setNext(next);
        } else {
            head = next;
        }

        if (next != null) {
            next.setPrevious(previous);
        }

        node.setPrevious(null);
        node.setNext(null);
    }

    
    // INSERT A HOLE IN ADDRESS ORDER


    private void insertHole(HoleNode node) {

        // Case 1: Empty list.
        if (head == null) {

            head = node;
            return;
        }

        // Case 2: Insert before the current head.
        if (node.getStartBlock() < head.getStartBlock()) {

            node.setNext(head);
            head.setPrevious(node);

            head = node;
            return;
        }

        // Case 3: Find the correct insertion position.
        HoleNode current = head;

        while (current.getNext() != null
                && current.getNext().getStartBlock()
                    < node.getStartBlock()) {

            current = current.getNext();
        }

        HoleNode next = current.getNext();

        node.setPrevious(current);
        node.setNext(next);

        current.setNext(node);

        if (next != null) {
            next.setPrevious(node);
        }
    }

    // =========================================
    // COALESCE ADJACENT FREE HOLES
    // =========================================

    private void coalesce(HoleNode node) {

        HoleNode current = node;
        HoleNode previous = current.getPrevious();

        // Merge with the previous hole.
        if (previous != null
                && (long) previous.getEndBlock() + 1
                    == current.getStartBlock()) {

            previous.setRange(
                previous.getStartBlock(),
                previous.getLength() + current.getLength()
            );

            removeHole(current);

            current = previous;
        }

        // Merge with the next hole.
        HoleNode next = current.getNext();

        if (next != null
                && (long) current.getEndBlock() + 1
                    == next.getStartBlock()) {

            current.setRange(
                current.getStartBlock(),
                current.getLength() + next.getLength()
            );

            removeHole(next);
        }
    }

 
    // ALGORITHM INFORMATION AND METRICS


    @Override
    public String getName() {
        return "Improved - Address-Ordered Hole List";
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

        HoleNode current = head;

        while (current != null) {

            largest = Math.max(
                largest, current.getLength()
            );

            current = current.getNext();
        }

        return largest;
    }

    public int getHoleCount() {

        int count = 0;

        HoleNode current = head;

        while (current != null) {

            count++;
            current = current.getNext();
        }

        return count;
    }

    // =========================================
    // DEBUGGING AND CORRECTNESS TESTING
    // =========================================

    public int getOwner(int blockNumber) {
        return ownership.getOwner(blockNumber);
    }

    public long getTotalOwnedBlocks() {
        return ownership.getTotalOwnedBlocks();
    }

    public void printMemory() {

        System.out.print("Memory: ");

        for (long i = 1;
                i <= config.getTotalBlocks(); i++) {

            int owner = ownership.getOwner((int) i);

            if (owner == 0) {
                System.out.print(". ");
            } else {
                System.out.print(owner + " ");
            }
        }

        System.out.println();
    }

    public void printHoles() {

        System.out.print("Free Holes: ");

        HoleNode current = head;

        if (current == null) {

            System.out.println("NONE");
            return;
        }

        while (current != null) {

            System.out.print(current);

            if (current.getNext() != null) {
                System.out.print(" <-> ");
            }

            current = current.getNext();
        }

        System.out.println();
    }

    public void printOwnership() {
        ownership.printOwnership();
    }

    // =========================================
    // VALIDATE HOLE LIST INVARIANTS
    // =========================================

    public boolean validateStructure() {

        long countedFree = 0;

        HoleNode current = head;
        HoleNode previous = null;

        while (current != null) {

            // Validate the hole range.
            if (!config.isValidRange(
                    current.getStartBlock(),
                    current.getLength())) {
                return false;
            }

            // Validate the previous pointer.
            if (current.getPrevious() != previous) {
                return false;
            }

            // Holes must be ordered, non-overlapping,
            // and non-adjacent.
            if (previous != null
                    && (long) previous.getEndBlock() + 1
                        >= current.getStartBlock()) {
                return false;
            }

            countedFree += current.getLength();

            previous = current;
            current = current.getNext();
        }

        // Validate the free-block counter.
        if (countedFree != freeBlocks) {
            return false;
        }

        // Validate memory conservation.
        return countedFree + ownership.getTotalOwnedBlocks()
            == config.getTotalBlocks();
    }
}
