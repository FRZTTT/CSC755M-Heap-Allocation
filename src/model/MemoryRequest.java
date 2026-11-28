
package model;

public class MemoryRequest {

    public enum Type {
        ALLOCATION,
        DEALLOCATION
    }

    private final Type type;

    private final long allocationId;
    private final int processId;

    private final long requestedBytes;

    private final int offset;
    private final int blockCount;

    private MemoryRequest(
            Type type,
            long allocationId,
            int processId,
            long requestedBytes,
            int offset,
            int blockCount) {

        this.type = type;
        this.allocationId = allocationId;
        this.processId = processId;
        this.requestedBytes = requestedBytes;
        this.offset = offset;
        this.blockCount = blockCount;
    }

    // =========================================
    // CREATE ALLOCATION REQUEST
    // =========================================

    public static MemoryRequest allocation(
            long allocationId,
            int processId,
            long requestedBytes) {

        if (allocationId <= 0
                || processId <= 0
                || requestedBytes <= 0) {

            throw new IllegalArgumentException(
                "Invalid allocation request."
            );
        }

        return new MemoryRequest(
            Type.ALLOCATION,
            allocationId,
            processId,
            requestedBytes,
            0,
            0
        );
    }

    // =========================================
    // CREATE DEALLOCATION REQUEST
    // =========================================

    public static MemoryRequest deallocation(
            long allocationId,
            int processId,
            int offset,
            int blockCount) {

        if (allocationId <= 0
                || processId <= 0
                || offset < 0
                || blockCount <= 0) {

            throw new IllegalArgumentException(
                "Invalid deallocation request."
            );
        }

        return new MemoryRequest(
            Type.DEALLOCATION,
            allocationId,
            processId,
            0,
            offset,
            blockCount
        );
    }

    // =========================================
    // GETTERS
    // =========================================

    public Type getType() {
        return type;
    }

    public long getAllocationId() {
        return allocationId;
    }

    public int getProcessId() {
        return processId;
    }

    public long getRequestedBytes() {
        return requestedBytes;
    }

    public int getOffset() {
        return offset;
    }

    public int getBlockCount() {
        return blockCount;
    }

    public boolean isAllocation() {
        return type == Type.ALLOCATION;
    }

    public boolean isDeallocation() {
        return type == Type.DEALLOCATION;
    }

    // =========================================
    // CSV REPRESENTATION
    // =========================================

    public static String csvHeader() {

        return "type,allocation_id,process_id,"
            + "requested_bytes,offset,block_count";
    }

    public String toCsv() {

        return type + ","
            + allocationId + ","
            + processId + ","
            + requestedBytes + ","
            + offset + ","
            + blockCount;
    }

    // =========================================
    // READ REQUEST FROM CSV
    // =========================================

    public static MemoryRequest fromCsv(String line) {

        String[] values = line.split(",", -1);

        if (values.length != 6) {

            throw new IllegalArgumentException(
                "Invalid request CSV format: " + line
            );
        }

        Type type =
            Type.valueOf(values[0].trim());

        long allocationId =
            Long.parseLong(values[1].trim());

        int processId =
            Integer.parseInt(values[2].trim());

        long requestedBytes =
            Long.parseLong(values[3].trim());

        int offset =
            Integer.parseInt(values[4].trim());

        int blockCount =
            Integer.parseInt(values[5].trim());

        if (type == Type.ALLOCATION) {

            if (offset != 0 || blockCount != 0) {

                throw new IllegalArgumentException(
                    "Invalid allocation CSV fields."
                );
            }

            return allocation(
                allocationId,
                processId,
                requestedBytes
            );

        } else {

            if (requestedBytes != 0) {

                throw new IllegalArgumentException(
                    "Invalid deallocation CSV fields."
                );
            }

            return deallocation(
                allocationId,
                processId,
                offset,
                blockCount
            );
        }
    }

    // =========================================
    // DEBUGGING OUTPUT
    // =========================================

    @Override
    public String toString() {

        if (isAllocation()) {

            return "ALLOCATE"
                + " [ID=" + allocationId
                + ", Process=" + processId
                + ", Bytes=" + requestedBytes
                + "]";

        } else {

            return "DEALLOCATE"
                + " [ID=" + allocationId
                + ", Process=" + processId
                + ", Offset=" + offset
                + ", Blocks=" + blockCount
                + "]";
        }
    }
}
