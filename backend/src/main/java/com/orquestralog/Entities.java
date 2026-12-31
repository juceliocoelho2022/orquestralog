package com.orquestralog;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.orquestralog.Domain.*;

@Entity @Table(name="party")
class Party {
    @Id UUID id = UUID.randomUUID();
    @Version long version;
    @Enumerated(EnumType.STRING) PartyKind kind;
    String name; String email; String country; boolean active = true; Instant createdAt;
    protected Party() {}
    public UUID getId() { return id; }
    public PartyKind getKind() { return kind; }
    public String getName() { return name; }
    public boolean isActive() { return active; }
}
@Entity @Table(name="vehicle")
class Vehicle {
    @Id UUID id = UUID.randomUUID(); @Version long version;
    String plate; String model; @Column(precision=14,scale=2) BigDecimal capacityKg;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="carrier_id") Party carrier;
    boolean active = true;
    protected Vehicle() {}
    public UUID getId() { return id; }
    public String getPlate() { return plate; }
    public BigDecimal getCapacityKg() { return capacityKg; }
    public Party getCarrier() { return carrier; }
    public boolean isActive() { return active; }
}
@Entity @Table(name="shipment")
class Shipment {
    @Id UUID id = UUID.randomUUID(); @Version long version;
    long eventSequence;
    String tracking; String description;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="customer_id") Party customer;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="carrier_id") Party carrier;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="driver_id") Party driver;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="vehicle_id") Vehicle vehicle;
    String origin; String originCountry; String destination; String destinationCountry;
    @Enumerated(EnumType.STRING) Mode transportMode;
    @Enumerated(EnumType.STRING) Status status = Status.PLANNED;
    @Enumerated(EnumType.STRING) Priority priority;
    Instant eta; Instant deliveredAt;
    @Column(precision=14,scale=2) BigDecimal weightKg;
    @Column(precision=14,scale=2) BigDecimal freightAmount;
    String currency; Instant createdAt;
    protected Shipment() {}
    public UUID getId() { return id; }
    public String getTracking() { return tracking; }
}
@Entity @Table(name="tracking_event")
class TrackingEvent {
    @Id UUID id = UUID.randomUUID();
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="shipment_id") Shipment shipment;
    @Enumerated(EnumType.STRING) Status status;
    String location; String note; String actor; Instant occurredAt;
    String source = "manual"; String externalEventId;
    protected TrackingEvent() {}
}
@Entity @Table(name="incident")
class Incident {
    @Id UUID id = UUID.randomUUID(); @Version long version;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="shipment_id") Shipment shipment;
    String title; String description;
    @Enumerated(EnumType.STRING) Severity severity;
    @Enumerated(EnumType.STRING) IncidentStatus status = IncidentStatus.OPEN;
    String resolution; Instant createdAt; Instant resolvedAt;
    protected Incident() {}
}
@Entity @Table(name="audit_entry")
class AuditEntry {
    @Id UUID id = UUID.randomUUID(); String actor; String action; String entityId; String detail; Instant occurredAt;
    protected AuditEntry() {}
}
@Entity @Table(name="agent_run")
class AgentRun {
    @Id UUID id = UUID.randomUUID(); String actor; String question; String provider;
    @Column(columnDefinition="text") String answer;
    @Column(columnDefinition="text") String tools;
    Instant createdAt;
    protected AgentRun() {}
}

@Entity @Table(name="inbound_tracking_event")
class InboundTrackingEvent {
    @Id UUID id = UUID.randomUUID(); @Version long version;
    String source; String eventKey; String tracking;
    @Enumerated(EnumType.STRING) Status status;
    String location; String note; Instant occurredAt; Instant receivedAt; Instant processedAt;
    @Enumerated(EnumType.STRING) InboundState state = InboundState.PENDING;
    String reason; int attempts; UUID appliedEventId;
    protected InboundTrackingEvent() {}
}
