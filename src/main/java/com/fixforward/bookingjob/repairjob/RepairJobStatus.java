package com.fixforward.bookingjob.repairjob;

/**
 * Repair progress states listed in the FixForward project brief.
 */
public enum RepairJobStatus {
    BOOKING_CONFIRMED,
    TECHNICIAN_ASSIGNED,
    TECHNICIAN_ON_THE_WAY,
    INSPECTION_IN_PROGRESS,
    REPAIR_IN_PROGRESS,
    REPAIR_COMPLETED,
    CUSTOMER_CONFIRMATION;

    /**
     * The brief requires backend-enforced transitions but does not define
     * the complete graph. This implementation adopts the listed linear order.
     */
    public RepairJobStatus next() {
        return switch (this) {
            case BOOKING_CONFIRMED -> TECHNICIAN_ASSIGNED;
            case TECHNICIAN_ASSIGNED -> TECHNICIAN_ON_THE_WAY;
            case TECHNICIAN_ON_THE_WAY -> INSPECTION_IN_PROGRESS;
            case INSPECTION_IN_PROGRESS -> REPAIR_IN_PROGRESS;
            case REPAIR_IN_PROGRESS -> REPAIR_COMPLETED;
            case REPAIR_COMPLETED -> CUSTOMER_CONFIRMATION;
            case CUSTOMER_CONFIRMATION -> null;
        };
    }
}
