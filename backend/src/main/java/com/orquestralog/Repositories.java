package com.orquestralog;

import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.repository.query.Param;
import com.orquestralog.Domain.*;
import org.springframework.data.jpa.repository.*;

interface PartyRepository extends JpaRepository<Party,UUID> {
    List<Party> findByKindOrderByName(PartyKind kind);
}
interface VehicleRepository extends JpaRepository<Vehicle,UUID> {}
interface ShipmentRepository extends JpaRepository<Shipment,UUID>, JpaSpecificationExecutor<Shipment> {
    Optional<Shipment> findByTrackingIgnoreCase(String tracking);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select s from Shipment s where upper(s.tracking) = upper(:tracking)")
    Optional<Shipment> lockByTracking(@Param("tracking") String tracking);
}
interface TrackingRepository extends JpaRepository<TrackingEvent,UUID> {
    List<TrackingEvent> findByShipmentIdOrderByOccurredAtDesc(UUID shipmentId);
    Optional<TrackingEvent> findFirstByShipmentIdOrderByOccurredAtDesc(UUID shipmentId);
}
interface IncidentRepository extends JpaRepository<Incident,UUID> {
    List<Incident> findByShipmentIdOrderByCreatedAtDesc(UUID shipmentId);
}
interface AuditRepository extends JpaRepository<AuditEntry,UUID> {}
interface AgentRunRepository extends JpaRepository<AgentRun,UUID> {}

interface InboundTrackingRepository extends JpaRepository<InboundTrackingEvent,UUID>, JpaSpecificationExecutor<InboundTrackingEvent> {
    Optional<InboundTrackingEvent> findBySourceAndEventKey(String source,String eventKey);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select e from InboundTrackingEvent e where e.id = :id")
    Optional<InboundTrackingEvent> lockById(@Param("id") UUID id);
    long countByState(InboundState state);
}
