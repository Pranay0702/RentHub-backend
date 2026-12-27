package com.rentHub.visit.entity;

import java.util.Set;

public enum VisitStatus {
    /** Waiting for the landlord. */
    REQUESTED,
    /** The landlord suggested another time and waits for the student. */
    PROPOSED,
    ACCEPTED,
    DECLINED,
    CANCELLED,
    /** An accepted visit whose time has passed. */
    COMPLETED,
    /** Nobody agreed before the time passed. */
    EXPIRED;

    public static final Set<VisitStatus> OPEN = Set.of(REQUESTED, PROPOSED, ACCEPTED);

    public boolean isOpen() {
        return OPEN.contains(this);
    }
}
