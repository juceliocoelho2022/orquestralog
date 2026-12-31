package com.orquestralog;

import java.util.*;
import com.orquestralog.Domain.*;
import org.springframework.data.jpa.repository.*;

interface PartyRepository extends JpaRepository<Party,UUID> {
    List<Party> findByKindOrderByName(PartyKind kind);
}
interface VehicleRepository extends JpaRepository<Vehicle,UUID> {}
interface ShipmentRepository extends JpaRepository<Shipment,UUID>, JpaSpecificationExecutor<Shipment> {
    Optional<Shipment> findByTrackingIgnoreCase(String tracking);
}
interface TrackingRepository extends JpaRepository<TrackingEvent,UUID> {
    List<TrackingEvent> findByShipmentIdOrderByOccurredAtDesc(UUID shipmentId);
}
interface IncidentRepository extends JpaRepository<Incident,UUID> {
    List<Incident> findByShipmentIdOrderByCreatedAtDesc(UUID shipmentId);
}
interface AuditRepository extends JpaRepository<AuditEntry,UUID> {}
interface AgentRunRepository extends JpaRepository<AgentRun,UUID> {}
