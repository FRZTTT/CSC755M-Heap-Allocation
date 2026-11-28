
package datastructure;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import model.MemoryConfig;

public class OwnershipTable {

    private final MemoryConfig config;

    // Process ID -> TreeMap<Start Block, Block Count>
    private final Map<Integer, TreeMap<Integer, Integer>> tables;

    public OwnershipTable(MemoryConfig config) {

        this.config = config;
        this.tables = new HashMap<>();
    }

    // =========================================
    // RECORD A SUCCESSFUL ALLOCATION
    // =========================================

    public void recordAllocation(
            int processId,
            int startBlock,
            int blockCount) {

        if (!config.isValidProcess(processId)
                || !config.isValidRange(startBlock, blockCount)) {

            throw new IllegalArgumentException(
                "Invalid allocation range or process."
            );
        }

        TreeMap<Integer, Integer> runs =
            tables.computeIfAbsent(
                processId, id -> new TreeMap<>()
            );

        long endBlock = (long) startBlock + blockCount - 1;

        Map.Entry<Integer, Integer> previous =
            runs.floorEntry(startBlock);

        if (previous != null) {

            long previousEnd =
                (long) previous.getKey()
                + previous.getValue() - 1;

            if (previousEnd >= startBlock) {
                throw new IllegalStateException(
                    "Overlapping ownership range."
                );
            }
        }

        Map.Entry<Integer, Integer> next =
            runs.ceilingEntry(startBlock);

        if (next != null && next.getKey() <= endBlock) {

            throw new IllegalStateException(
                "Overlapping ownership range."
            );
        }

        runs.put(startBlock, blockCount);
    }

    // =========================================
    // CHECK OWNERSHIP OF AN ENTIRE RANGE
    // =========================================

    public boolean ownsRange(
            int processId,
            int startBlock,
            int blockCount) {

        if (!config.isValidProcess(processId)
                || !config.isValidRange(startBlock, blockCount)) {
            return false;
        }

        TreeMap<Integer, Integer> runs =
            tables.get(processId);

        if (runs == null || runs.isEmpty()) {
            return false;
        }

        long current = startBlock;
        long endBlock = (long) startBlock + blockCount - 1;

        // Check every ownership run covering the range.
        while (current <= endBlock) {

            Map.Entry<Integer, Integer> entry =
                runs.floorEntry((int) current);

            if (entry == null) {
                return false;
            }

            long runEnd =
                (long) entry.getKey()
                + entry.getValue() - 1;

            // A gap means the process does not own
            // the entire requested range.
            if (runEnd < current) {
                return false;
            }

            current = runEnd + 1;
        }

        return true;
    }

    // =========================================
    // RELEASE AN OWNED RANGE
    // =========================================

    public boolean releaseRange(
            int processId,
            int startBlock,
            int blockCount) {

        // Validate the entire range before modifying it.
        if (!ownsRange(processId, startBlock, blockCount)) {
            return false;
        }

        TreeMap<Integer, Integer> runs =
            tables.get(processId);

        long current = startBlock;
        long endBlock =
            (long) startBlock + blockCount - 1;

        while (current <= endBlock) {

            Map.Entry<Integer, Integer> entry =
                runs.floorEntry((int) current);

            int runStart = entry.getKey();

            long runEnd =
                (long) runStart
                + entry.getValue() - 1;

            // Remove the original ownership run.
            runs.remove(runStart);

            // Preserve the portion before the released range.
            if (runStart < current) {

                int leftLength =
                    (int) (current - runStart);

                runs.put(runStart, leftLength);
            }

            // Preserve the portion after the released range.
            if (runEnd > endBlock) {

                int rightStart = (int) (endBlock + 1);

                int rightLength =
                    (int) (runEnd - endBlock);

                runs.put(rightStart, rightLength);
            }

            current = runEnd + 1;
        }

        // Remove empty process tables.
        if (runs.isEmpty()) {
            tables.remove(processId);
        }

        return true;
    }

    // =========================================
    // CORRECTNESS TESTING AND DEBUGGING
    // =========================================

    public int getOwnedBlocks(int processId) {

        TreeMap<Integer, Integer> runs =
            tables.get(processId);

        if (runs == null) {
            return 0;
        }

        int total = 0;

        for (int length : runs.values()) {
            total += length;
        }

        return total;
    }

    public long getTotalOwnedBlocks() {

        long total = 0;

        for (TreeMap<Integer, Integer> runs : tables.values()) {

            for (int length : runs.values()) {
                total += length;
            }
        }

        return total;
    }

    public int getRunCount(int processId) {

        TreeMap<Integer, Integer> runs =
            tables.get(processId);

        return runs == null ? 0 : runs.size();
    }

    public TreeMap<Integer, Integer> getRuns(int processId) {

        TreeMap<Integer, Integer> runs =
            tables.get(processId);

        // Return a copy to protect internal data.
        return runs == null
            ? new TreeMap<>()
            : new TreeMap<>(runs);
    }

    public int getOwner(int blockNumber) {

        if (!config.isValidRange(blockNumber, 1)) {

            throw new IllegalArgumentException(
                "Invalid block number."
            );
        }

        for (Map.Entry<Integer, TreeMap<Integer, Integer>>
                process : tables.entrySet()) {

            Map.Entry<Integer, Integer> run =
                process.getValue().floorEntry(blockNumber);

            if (run != null) {

                long runEnd =
                    (long) run.getKey()
                    + run.getValue() - 1;

                if (blockNumber <= runEnd) {
                    return process.getKey();
                }
            }
        }

        // Zero means the block is free.
        return 0;
    }

    public void printOwnership() {

        System.out.println("OWNERSHIP TABLE");

        for (int processId = 1;
                processId <= config.getProcessCount();
                processId++) {

            System.out.println(
                "Process " + processId
                + ": " + getRuns(processId)
            );
        }
    }
}
