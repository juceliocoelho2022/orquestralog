package com.orquestralog;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import com.orquestralog.Domain.*;

public final class Api {
    private Api() {}
    public record PartyInput(@NotBlank @Size(max=120) String name,
        @NotBlank @Email @Size(max=180) String email,
        @NotBlank @Pattern(regexp="[A-Za-z]{2}") String country,
        boolean active, @PositiveOrZero long version) {}
    public record PartyView(UUID id, long version, PartyKind kind, String name, String email, String country, boolean active) {}
    public record VehicleInput(@NotBlank @Size(max=20) String plate, @NotBlank @Size(max=100) String model,
        @NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) BigDecimal capacityKg,
        @NotNull UUID carrierId, boolean active, @PositiveOrZero long version) {}
    public record VehicleView(UUID id, long version, String plate, String model, BigDecimal capacityKg,
        UUID carrierId, String carrierName, boolean active) {}
    public record ShipmentInput(@NotBlank @Size(max=240) String description,
        @NotNull UUID customerId, @NotNull UUID carrierId, UUID driverId, UUID vehicleId,
        @NotBlank @Size(max=120) String origin, @NotBlank @Pattern(regexp="[A-Za-z]{2}") String originCountry,
        @NotBlank @Size(max=120) String destination, @NotBlank @Pattern(regexp="[A-Za-z]{2}") String destinationCountry,
        @NotNull Mode transportMode, @NotNull Priority priority, @NotNull Instant eta,
        @NotNull @DecimalMin("0.01") @Digits(integer=12,fraction=2) BigDecimal weightKg,
        @NotNull @DecimalMin("0.00") @Digits(integer=12,fraction=2) BigDecimal freightAmount,
        @NotBlank @Pattern(regexp="[A-Za-z]{3}") String currency, @PositiveOrZero long version) {}
    public record ShipmentView(UUID id, long version, String tracking, String description,
        UUID customerId, String customerName, UUID carrierId, String carrierName,
        UUID driverId, String driverName, UUID vehicleId, String vehiclePlate,
        String origin, String originCountry, String destination, String destinationCountry,
        Mode transportMode, Status status, Priority priority, Instant eta, Instant deliveredAt,
        BigDecimal weightKg, BigDecimal freightAmount, String currency, Instant createdAt,
        boolean overdue, long openIncidents) {}
    public record EventInput(@NotNull Status status, @NotBlank @Size(max=160) String location,
        @NotBlank @Size(max=1000) String note, @PositiveOrZero long version) {}
    public record EventView(UUID id, Status status, String location, String note, String actor, Instant occurredAt, String source, String externalEventId) {}
    public record ShipmentDetail(ShipmentView shipment, List<EventView> events, List<IncidentView> incidents) {}
    public record IncidentInput(@NotNull UUID shipmentId, @NotBlank @Size(max=160) String title,
        @NotBlank @Size(max=2000) String description, @NotNull Severity severity) {}
    public record IncidentUpdate(@NotNull IncidentStatus status, @Size(max=2000) String resolution,
        @PositiveOrZero long version) {}
    public record IncidentView(UUID id, long version, UUID shipmentId, String tracking, String title,
        String description, Severity severity, IncidentStatus status, String resolution, Instant createdAt, Instant resolvedAt) {}
    public record AuditView(UUID id, String actor, String action, String entityId, String detail, Instant occurredAt) {}
    public record PageView<T>(List<T> content, long totalElements, int totalPages, int page, int size) {}
    public record Dashboard(long total, long active, long overdue, long delivered, long openIncidents,
        Double onTimeRate, Map<String,Long> byStatus, Map<String,Long> byMode,
        Map<String,BigDecimal> freightByCurrency, List<ShipmentView> attention, Instant generatedAt) {}
    public record InboundTrackingInput(
        @NotBlank @Pattern(regexp="[A-Za-z0-9][A-Za-z0-9._-]{0,63}") String source,
        @NotBlank @Size(max=120) String eventId, @NotBlank @Size(max=40) String tracking,
        @NotNull Status status, @NotBlank @Size(max=160) String location,
        @NotBlank @Size(max=1000) String note, @NotNull Instant occurredAt) {}
    public record InboundTrackingView(UUID id, String source, String eventId, String tracking, Status status,
        String location, String note, Instant occurredAt, Instant receivedAt, Instant processedAt,
        InboundState state, String reason, int attempts, boolean duplicate) {}
    public record InboundTrackingSummary(long total, long applied, long rejected, long pending) {}
    public record Ask(@NotBlank @Size(max=2000) String question) {}
    public record ToolUse(String tool, String description) {}
    public record AgentAnswer(UUID runId, String provider, String answer, String warning,
        List<ToolUse> tools, List<String> sources, Instant generatedAt) {}
}
