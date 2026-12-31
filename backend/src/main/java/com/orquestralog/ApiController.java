package com.orquestralog;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.orquestralog.Api.*;
import com.orquestralog.Domain.*;

@RestController @RequestMapping("/api")
class ApiController {
    private final LogisticsService service; private final AuditService audit; private final AgentService agent;
    private final boolean demo;
    ApiController(LogisticsService s,AuditService a,AgentService agent,@Value("${app.seed-demo}") boolean demo) {
        service=s;audit=a;this.agent=agent;this.demo=demo;
    }
    @GetMapping("/me") Map<String,Object> me(Authentication a) {
        return Map.of("username",a.getName(),"role",a.getAuthorities().iterator().next().getAuthority().replace("ROLE_",""),"demo",demo,"version","0.2.0");
    }
    @GetMapping("/dashboard") Dashboard dashboard() { return service.dashboard(); }
    @GetMapping("/parties/{kind}") List<PartyView> parties(@PathVariable PartyKind kind) { return service.parties(kind); }
    @PostMapping(value="/parties/{kind}",consumes=MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')") PartyView party(@PathVariable PartyKind kind,@Valid @RequestBody PartyInput d) {return service.saveParty(kind,null,d);}
    @PutMapping(value="/parties/{kind}/{id}",consumes=MediaType.APPLICATION_JSON_VALUE) @PreAuthorize("hasRole('ADMIN')")
    PartyView party(@PathVariable PartyKind kind,@PathVariable UUID id,@Valid @RequestBody PartyInput d) {return service.saveParty(kind,id,d);}
    @GetMapping("/vehicles") List<VehicleView> vehicles() {return service.vehicles();}
    @PostMapping(value="/vehicles",consumes=MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasRole('ADMIN')")
    VehicleView vehicle(@Valid @RequestBody VehicleInput d) {return service.saveVehicle(null,d);}
    @PutMapping(value="/vehicles/{id}",consumes=MediaType.APPLICATION_JSON_VALUE) @PreAuthorize("hasRole('ADMIN')")
    VehicleView vehicle(@PathVariable UUID id,@Valid @RequestBody VehicleInput d) {return service.saveVehicle(id,d);}
    @GetMapping("/shipments") PageView<ShipmentView> shipments(@RequestParam(defaultValue="") String q,
        @RequestParam(required=false) Status status,@RequestParam(defaultValue="false") boolean overdue,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {return service.shipments(q,status,overdue,page,size);}
    @GetMapping(value="/shipments/export.csv",produces="text/csv;charset=UTF-8") ResponseEntity<String> export(
        @RequestParam(defaultValue="") String q,@RequestParam(required=false) Status status,@RequestParam(defaultValue="false") boolean overdue) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=orquestralog-cargas.csv").body(service.csv(q,status,overdue));
    }
    @GetMapping("/shipments/{id}") ShipmentDetail detail(@PathVariable UUID id) {return service.detail(id);}
    @PostMapping(value="/shipments",consumes=MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')") ShipmentView create(@Valid @RequestBody ShipmentInput d) {return service.saveShipment(null,d);}
    @PutMapping(value="/shipments/{id}",consumes=MediaType.APPLICATION_JSON_VALUE) @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    ShipmentView edit(@PathVariable UUID id,@Valid @RequestBody ShipmentInput d) {return service.saveShipment(id,d);}
    @PostMapping(value="/shipments/{id}/events",consumes=MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')") ShipmentDetail event(@PathVariable UUID id,@Valid @RequestBody EventInput d) {return service.event(id,d);}
    @GetMapping("/incidents") List<IncidentView> incidents(@RequestParam(required=false) IncidentStatus status) {return service.incidents(status);}
    @PostMapping(value="/incidents",consumes=MediaType.APPLICATION_JSON_VALUE) @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')") IncidentView incident(@Valid @RequestBody IncidentInput d) {return service.createIncident(d);}
    @PatchMapping(value="/incidents/{id}",consumes=MediaType.APPLICATION_JSON_VALUE) @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    IncidentView update(@PathVariable UUID id,@Valid @RequestBody IncidentUpdate d) {return service.updateIncident(id,d);}
    @GetMapping("/audit") @PreAuthorize("hasRole('ADMIN')") PageView<AuditView> audit(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="30") int size) {return audit.list(page,size);}
    @GetMapping("/assistant/status") Map<String,Object> agentStatus() {return agent.status();}
    @PostMapping(value="/assistant/query",consumes=MediaType.APPLICATION_JSON_VALUE)
    AgentAnswer ask(@Valid @RequestBody Ask d,Principal principal) {return agent.ask(d.question());}
}
