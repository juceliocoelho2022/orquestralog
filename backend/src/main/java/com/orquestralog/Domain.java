package com.orquestralog;

import java.util.Set;

public final class Domain {
    private Domain() {}
    public enum PartyKind { CUSTOMER, CARRIER, DRIVER }
    public enum Mode { ROAD, AIR, SEA, RAIL }
    public enum Priority { LOW, NORMAL, HIGH, CRITICAL }
    public enum Severity { LOW, MEDIUM, HIGH, CRITICAL }
    public enum InboundState { PENDING, APPLIED, REJECTED }
    public enum IncidentStatus { OPEN, IN_PROGRESS, RESOLVED }
    public enum Status {
        PLANNED, PICKED_UP, IN_TRANSIT, CUSTOMS, OUT_FOR_DELIVERY, DELIVERED, CANCELLED;
        public boolean terminal() { return this == DELIVERED || this == CANCELLED; }
        public boolean canMoveTo(Status next) {
            if (terminal()) return false;
            if (next == this || next == CANCELLED) return true;
            return switch (this) {
                case PLANNED -> next == PICKED_UP;
                case PICKED_UP -> next == IN_TRANSIT;
                case IN_TRANSIT -> Set.of(CUSTOMS, OUT_FOR_DELIVERY).contains(next);
                case CUSTOMS -> Set.of(IN_TRANSIT, OUT_FOR_DELIVERY).contains(next);
                case OUT_FOR_DELIVERY -> next == DELIVERED;
                default -> false;
            };
        }
    }
}
