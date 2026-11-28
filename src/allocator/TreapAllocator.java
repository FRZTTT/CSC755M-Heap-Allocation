
package allocator;

import datastructure.AugmentedTreap;
import datastructure.OwnershipTable;
import datastructure.TreapNode;
import model.Allocation;
import model.MemoryConfig;

public class TreapAllocator implements HeapAllocator {

    private final MemoryConfig config;
    private final OwnershipTable ownership;
    private final AugmentedTreap treap;

    private final boolean ownerAware;
    private final int[] homeBlocks;

    private int freeBlocks;

    public TreapAllocator(
            MemoryConfig config,
            boolean ownerAware,
            long seed) {

        this.config = config;
        this.ownerAware = ownerAware;

        this.ownership = new OwnershipTable(config);
        this.treap = new AugmentedTreap(seed);

        this.freeBlocks = config.getTotalBlocks();

        // Initially, all memory is one free hole.
        treap.insert(1, config.getTotalBlocks());

        // Initialize process home blocks.
        if (ownerAware) {

            homeBlocks = new int[config.getProcessCount() + 1];

            initializeHomeBlocks();

        } else {

            homeBlocks = null;
        }
    }

    // Constructor with a default reproducible seed.
    public TreapAllocator(
            MemoryConfig config,
            boolean ownerAware) {

        this(config, ownerAware, 42L);
    }


    // INITIALIZE HOME BLOCKS
  

    private void initializeHomeBlocks() {

        int spacing = config.getTotalBlocks()
            / config.getProcessCount();

        for (int p = 1;
                p <= config.getProcessCount(); p++) {

            homeBlocks[p] = 1 + (p - 1) * spacing;
        }
    }

    // ALLOCATION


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

        TreapNode selectedHole = null;
        int allocationStart = -1;

        // OWNER-AWARE PLACEMENT
  

        if (ownerAware) {

            int home = homeBlocks[processId];

            // Step 1: Check the hole containing
            // the process's home block.
            TreapNode containing =
                treap.findContaining(home);

            if (containing != null) {

                long available =
                    (long) containing.getEndBlock()
                    - home + 1;

                if (available >= needed) {

                    selectedHole = containing;
                    allocationStart = home;
                }
            }

            // Step 2: Find the earliest fitting
            // hole at or after the home block.
            if (selectedHole == null) {

                selectedHole =
                    treap.findFirstFitAtOrAfter(
                        home, needed
                    );

                if (selectedHole != null) {

                    allocationStart =
                        selectedHole.getStartBlock();
                }
            }
        }

        
        // FIRST-FIT CONTROL OR FALLBACK


        // Used directly by the control variant,
        // or when owner-aware placement fails.
        if (selectedHole == null) {

            selectedHole = treap.findFirstFit(needed);

            if (selectedHole == null) {

                return null;
            }

            allocationStart =
                selectedHole.getStartBlock();
        }


        // APPLY THE ALLOCATION
       

        int holeStart = selectedHole.getStartBlock();
        int holeEnd = selectedHole.getEndBlock();

        int allocationEnd =
            allocationStart + (needed - 1);

        // Record the allocated ownership range.
        ownership.recordAllocation(
            processId,
            allocationStart,
            needed
        );

        // Remove the selected free hole.
        treap.delete(holeStart);

        // Preserve unused space on the left.
        int leftLength = allocationStart - holeStart;

        if (leftLength > 0) {

            treap.insert(
                holeStart,
                leftLength
            );
        }

        // Preserve unused space on the right.
        int rightLength = holeEnd - allocationEnd;

        if (rightLength > 0) {

            treap.insert(
                allocationEnd + 1,
                rightLength
            );
        }

        freeBlocks -= needed;

        // Move the process home after allocation.
        if (ownerAware) {

            long nextHome =
                (long) allocationEnd + 1;

            homeBlocks[processId] =
                nextHome > config.getTotalBlocks()
                ? 1
                : (int) nextHome;
        }

        return new Allocation(
            allocationStart,
            needed
        );
    }

 
    // DEALLOCATION


    @Override
    public boolean deallocate(
            int processId,
            int startBlock,
            int blockCount) {

        // Strict ownership validation.
        // Nothing is released if any block
        // does not belong to the process.
        if (!ownership.releaseRange(
                processId,
                startBlock,
                blockCount)) {

            return false;
        }

        int mergedStart = startBlock;

        int mergedEnd =
            startBlock + (blockCount - 1);

   
        // COALESCE WITH PREVIOUS HOLE


        TreapNode previous =
            treap.floor(startBlock);

        if (previous != null
                && (long) previous.getEndBlock() + 1
                    == mergedStart) {

            mergedStart =
                previous.getStartBlock();

            treap.delete(
                previous.getStartBlock()
            );
        }

        // =====================================
        // COALESCE WITH NEXT HOLE
        // =====================================

        TreapNode next =
            treap.ceiling(startBlock);

        if (next != null
                && (long) mergedEnd + 1
                    == next.getStartBlock()) {

            mergedEnd =
                next.getEndBlock();

            treap.delete(
                next.getStartBlock()
            );
        }

        // Insert the newly merged hole.
        int mergedLength =
            mergedEnd - mergedStart + 1;

        treap.insert(
            mergedStart,
            mergedLength
        );

        freeBlocks += blockCount;

        // Move the home block backward when
        // the process releases earlier memory.
        if (ownerAware
                && startBlock < homeBlocks[processId]) {

            homeBlocks[processId] = startBlock;
        }

        return true;
    }


    // ALGORITHM INFORMATION AND METRICS


    @Override
    public String getName() {

        if (ownerAware) {

            return "Optimized - Owner-Aware Fast Fit";
        }

        return "Control - Treap First Fit";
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

        // Constant-time access using maxLen.
        return treap.getLargestHole();
    }

    public int getHoleCount() {

        return treap.getHoleCount();
    }

    public long getTotalOwnedBlocks() {

        return ownership.getTotalOwnedBlocks();
    }

    public boolean isOwnerAware() {

        return ownerAware;
    }

    public int getHomeBlock(int processId) {

        if (!config.isValidProcess(processId)) {

            throw new IllegalArgumentException(
                "Invalid process ID."
            );
        }

        if (!ownerAware) {

            throw new IllegalStateException(
                "First-fit control has no home blocks."
            );
        }

        return homeBlocks[processId];
    }

    // DEBUGGING


    public int getOwner(int blockNumber) {

        return ownership.getOwner(blockNumber);
    }

    public void printMemory() {

        System.out.print("Memory: ");

        for (long i = 1;
                i <= config.getTotalBlocks(); i++) {

            int owner =
                ownership.getOwner((int) i);

            if (owner == 0) {

                System.out.print(". ");

            } else {

                System.out.print(owner + " ");
            }
        }

        System.out.println();
    }

    public void printHoles() {

        treap.printHoles();
    }

    public void printTree() {

        treap.printTree();
    }

    public void printOwnership() {

        ownership.printOwnership();
    }

    public void printHomeBlocks() {

        if (!ownerAware) {

            System.out.println(
                "Home Blocks: Not applicable"
            );

            return;
        }

        System.out.print("Home Blocks: ");

        for (int p = 1;
                p <= config.getProcessCount(); p++) {

            System.out.print(
                "P" + p + "=" + homeBlocks[p]
            );

            if (p < config.getProcessCount()) {

                System.out.print(" | ");
            }
        }

        System.out.println();
    }

    // STRUCTURE VALIDATION

    public boolean validateStructure() {

        // Check BST ordering, heap priorities,
        // maxLen, and coalescing invariants.
        if (!treap.validateStructure()) {

            return false;
        }

        // Check that every hole is within memory.
        for (TreapNode hole : treap.getHolesInOrder()) {

            if (!config.isValidRange(
                    hole.getStartBlock(),
                    hole.getLength())) {

                return false;
            }
        }

        // Verify the free-block counter.
        long countedFree =
            treap.getTotalFreeBlocks();

        if (countedFree != freeBlocks) {

            return false;
        }

        // Verify memory conservation.
        if (countedFree
                + ownership.getTotalOwnedBlocks()
                != config.getTotalBlocks()) {

            return false;
        }

        // Validate process home blocks.
        if (ownerAware) {

            for (int p = 1;
                    p <= config.getProcessCount(); p++) {

                if (!config.isValidRange(
                        homeBlocks[p], 1)) {

                    return false;
                }
            }
        }

        return true;
    }
}
