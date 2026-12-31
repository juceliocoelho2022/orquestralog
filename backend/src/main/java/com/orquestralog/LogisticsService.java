package com.orquestralog;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.orquestralog.Domain.*;
import com.orquestralog.Api.*;

@Service @Transactional(readOnly=true)
class LogisticsService {
    final PartyRepository parties; final VehicleRepository vehicles; final ShipmentRepository shipments;
    final TrackingRepository events; final IncidentRepository incidents; final AuditService audit; final Clock clock;
    LogisticsService(PartyRepository p,VehicleRepository v,ShipmentRepository s,TrackingRepository e,
        IncidentRepository i,AuditService a,Clock c) { parties=p;vehicles=v;shipments=s;events=e;incidents=i;audit=a;clock=c; }
    static ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND,"Registro não encontrado."); }
    static void check(boolean condition,String message) { if(!condition) throw new ResponseStatusException(HttpStatus.CONFLICT,message); }
    static void version(long expected,long actual) { check(expected==actual,"Este registro foi alterado. Atualize a tela antes de salvar."); }
    static String clean(String text) { return text.trim(); }
    static String country(String value) {
        String c=value.toUpperCase(Locale.ROOT);
        if(!Set.of(Locale.getISOCountries()).contains(c)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"País inválido. Utilize o código ISO de duas letras.");
        return c;
    }
    static String currency(String value) {
        try { return Currency.getInstance(value.toUpperCase(Locale.ROOT)).getCurrencyCode(); }
        catch(IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Moeda inválida. Utilize BRL, USD, EUR ou outro código ISO válido."); }
    }
    Party party(UUID id,PartyKind kind,boolean activeRequired) {
        var p=parties.findById(id).orElseThrow(LogisticsService::missing);
        check(p.getKind()==kind,"Tipo de cadastro incompatível.");
        check(!activeRequired||p.isActive(),"O cadastro selecionado está inativo."); return p;
    }
    PartyView view(Party p) { return new PartyView(p.id,p.version,p.kind,p.name,p.email,p.country,p.active); }
    List<PartyView> parties(PartyKind kind) { return parties.findByKindOrderByName(kind).stream().map(this::view).toList(); }
    @Transactional PartyView saveParty(PartyKind kind,UUID id,PartyInput d) {
        var p=id==null?new Party():party(id,kind,false);
        if(id!=null) version(d.version(),p.version); else p.createdAt=clock.instant();
        p.kind=kind; p.name=clean(d.name()); p.email=clean(d.email()); p.country=country(d.country()); p.active=d.active();
        parties.saveAndFlush(p); audit.record(id==null?"PARTY_CREATED":"PARTY_UPDATED",p.id,kind+": "+p.name); return view(p);
    }
    VehicleView view(Vehicle v) { return new VehicleView(v.id,v.version,v.plate,v.model,v.capacityKg,v.carrier.getId(),v.carrier.getName(),v.active); }
    List<VehicleView> vehicles() { return vehicles.findAll(Sort.by("plate")).stream().map(this::view).toList(); }
    @Transactional VehicleView saveVehicle(UUID id,VehicleInput d) {
        var v=id==null?new Vehicle():vehicles.findById(id).orElseThrow(LogisticsService::missing);
        if(id!=null) version(d.version(),v.version);
        var carrier=party(d.carrierId(),PartyKind.CARRIER,true);
        if(id!=null && !carrier.getId().equals(v.carrier.getId())) {
            check(shipments.findAll().stream().noneMatch(s->!s.status.terminal() && s.vehicle!=null && s.vehicle.getId().equals(id)),
                "O veículo está vinculado a uma carga ativa. Mantenha a transportadora até finalizar a operação.");
        }
        v.plate=clean(d.plate()).toUpperCase(Locale.ROOT); v.model=clean(d.model());v.capacityKg=d.capacityKg();v.carrier=carrier;v.active=d.active();
        vehicles.saveAndFlush(v);audit.record(id==null?"VEHICLE_CREATED":"VEHICLE_UPDATED",v.id,v.plate);return view(v);
    }
    Map<UUID,Long> openCounts() {
        return incidents.findAll().stream().filter(i->i.status!=IncidentStatus.RESOLVED)
            .collect(Collectors.groupingBy(i->i.shipment.getId(),Collectors.counting()));
    }
    boolean overdue(Shipment s) { return !s.status.terminal()&&s.eta.isBefore(clock.instant()); }
    ShipmentView view(Shipment s,Map<UUID,Long> counts) {
        return new ShipmentView(s.id,s.version,s.tracking,s.description,s.customer.getId(),s.customer.getName(),
            s.carrier.getId(),s.carrier.getName(),s.driver==null?null:s.driver.getId(),s.driver==null?null:s.driver.getName(),
            s.vehicle==null?null:s.vehicle.getId(),s.vehicle==null?null:s.vehicle.getPlate(),
            s.origin,s.originCountry,s.destination,s.destinationCountry,s.transportMode,s.status,s.priority,
            s.eta,s.deliveredAt,s.weightKg,s.freightAmount,s.currency,s.createdAt,overdue(s),counts.getOrDefault(s.id,0L));
    }
    Specification<Shipment> filter(String q,Status status,boolean onlyOverdue) {
        return (root,query,cb)->{
            var predicates=new ArrayList<Predicate>();
            if(q!=null&&!q.isBlank()) {
                String pattern="%"+q.trim().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("tracking")),pattern,'\\'),
                    cb.like(cb.lower(root.get("description")),pattern,'\\'),cb.like(cb.lower(root.get("origin")),pattern,'\\'),
                    cb.like(cb.lower(root.get("destination")),pattern,'\\'),cb.like(cb.lower(root.get("customer").get("name")),pattern,'\\')));
            }
            if(status!=null)predicates.add(cb.equal(root.get("status"),status));
            if(onlyOverdue){predicates.add(cb.lessThan(root.get("eta"),clock.instant()));predicates.add(root.get("status").in(Status.DELIVERED,Status.CANCELLED).not());}
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
    PageView<ShipmentView> shipments(String q,Status status,boolean onlyOverdue,int page,int size) {
        var p=shipments.findAll(filter(q,status,onlyOverdue),PageRequest.of(Math.max(0,page),Math.clamp(size,1,100),Sort.by("createdAt").descending()));
        var counts=openCounts();return new PageView<>(p.map(s->view(s,counts)).getContent(),p.getTotalElements(),p.getTotalPages(),p.getNumber(),p.getSize());
    }
    Shipment get(UUID id) { return shipments.findById(id).orElseThrow(LogisticsService::missing); }
    ShipmentDetail detail(UUID id) {
        var s=get(id);return new ShipmentDetail(view(s,openCounts()),events.findByShipmentIdOrderByOccurredAtDesc(id).stream()
            .map(e->new EventView(e.id,e.status,e.location,e.note,e.actor,e.occurredAt,e.source,e.externalEventId)).toList(),
            incidents.findByShipmentIdOrderByCreatedAtDesc(id).stream().map(this::view).toList());
    }
    @Transactional ShipmentView saveShipment(UUID id,ShipmentInput d) {
        var s=id==null?new Shipment():get(id);
        if(id!=null){version(d.version(),s.version);check(!s.status.terminal(),"Cargas finalizadas não podem ser editadas.");}
        else {s.createdAt=clock.instant();s.tracking="OLG-"+Year.now(clock)+"-"+s.id.toString().substring(0,8).toUpperCase(Locale.ROOT);}
        s.customer=party(d.customerId(),PartyKind.CUSTOMER,true);s.carrier=party(d.carrierId(),PartyKind.CARRIER,true);
        s.driver=d.driverId()==null?null:party(d.driverId(),PartyKind.DRIVER,true);
        s.vehicle=d.vehicleId()==null?null:vehicles.findById(d.vehicleId()).orElseThrow(LogisticsService::missing);
        if(s.vehicle!=null){check(s.vehicle.isActive(),"O veículo está inativo.");check(s.vehicle.getCarrier().getId().equals(s.carrier.getId()),"O veículo pertence a outra transportadora.");
            check(d.weightKg().compareTo(s.vehicle.getCapacityKg())<=0,"Peso superior à capacidade do veículo.");}
        check(d.transportMode()==Mode.ROAD || (s.driver==null&&s.vehicle==null),"Motorista e veículo são atribuídos somente ao modal rodoviário nesta versão.");
        s.description=clean(d.description());s.origin=clean(d.origin());s.originCountry=country(d.originCountry());
        s.destination=clean(d.destination());s.destinationCountry=country(d.destinationCountry());s.transportMode=d.transportMode();
        s.priority=d.priority();s.eta=d.eta();s.weightKg=d.weightKg();s.freightAmount=d.freightAmount();s.currency=currency(d.currency());
        shipments.saveAndFlush(s);
        if(id==null) addEvent(s,s.origin,"Carga cadastrada.");
        audit.record(id==null?"SHIPMENT_CREATED":"SHIPMENT_UPDATED",s.id,s.tracking);return view(s,openCounts());
    }
    void addEvent(Shipment s,String location,String note) {
        var e=new TrackingEvent();e.shipment=s;e.status=s.status;e.location=location;e.note=note;e.actor=AuditService.actor();e.occurredAt=clock.instant();events.save(e);
    }
    @Transactional ShipmentDetail event(UUID id,EventInput d) {
        var s=get(id);version(d.version(),s.version);check(s.status.canMoveTo(d.status()),"Transição de status não permitida: "+s.status+" → "+d.status());
        var previous=s.status;s.status=d.status();if(s.status==Status.DELIVERED)s.deliveredAt=clock.instant();
        // Mesmo status gera movimentação e incrementa a versão para detectar concorrência.
        s.eventSequence++;shipments.flush();
        addEvent(s,clean(d.location()),clean(d.note()));
        audit.record("SHIPMENT_EVENT",s.id,previous+" → "+s.status+" | "+clean(d.location()));
        return detail(id);
    }
    IncidentView view(Incident i) { return new IncidentView(i.id,i.version,i.shipment.getId(),i.shipment.getTracking(),i.title,i.description,i.severity,i.status,i.resolution,i.createdAt,i.resolvedAt); }
    List<IncidentView> incidents(IncidentStatus status) { return incidents.findAll(Sort.by("createdAt").descending()).stream().filter(i->status==null||i.status==status).map(this::view).toList(); }
    @Transactional IncidentView createIncident(IncidentInput d) {
        var s=get(d.shipmentId());check(s.status!=Status.CANCELLED,"Não é possível abrir ocorrência em carga cancelada.");
        var i=new Incident();i.shipment=s;i.title=clean(d.title());i.description=clean(d.description());i.severity=d.severity();i.createdAt=clock.instant();
        incidents.saveAndFlush(i);audit.record("INCIDENT_CREATED",i.id,s.tracking+": "+i.title);return view(i);
    }
    @Transactional IncidentView updateIncident(UUID id,IncidentUpdate d) {
        var i=incidents.findById(id).orElseThrow(LogisticsService::missing);version(d.version(),i.version);
        check(i.status!=IncidentStatus.RESOLVED,"Ocorrência já resolvida.");
        check(d.status()!=IncidentStatus.OPEN || i.status==IncidentStatus.OPEN,"A ocorrência em atendimento não pode voltar para aberta.");
        if(d.status()==IncidentStatus.RESOLVED) {
            check(d.resolution()!=null&&!d.resolution().isBlank(),"Descreva a solução antes de resolver.");
            i.resolution=clean(d.resolution());i.resolvedAt=clock.instant();
        }
        i.status=d.status();incidents.saveAndFlush(i);audit.record("INCIDENT_UPDATED",i.id,i.status.name());return view(i);
    }
    Dashboard dashboard() {
        var all=shipments.findAll();var counts=openCounts();var byStatus=new LinkedHashMap<String,Long>();var byMode=new LinkedHashMap<String,Long>();
        for(var x:Status.values())byStatus.put(x.name(),all.stream().filter(s->s.status==x).count());
        for(var x:Mode.values())byMode.put(x.name(),all.stream().filter(s->s.transportMode==x).count());
        var freight=new TreeMap<String,BigDecimal>();all.stream().filter(s->s.status!=Status.CANCELLED).forEach(s->freight.merge(s.currency,s.freightAmount,BigDecimal::add));
        long delivered=all.stream().filter(s->s.status==Status.DELIVERED).count();
        long onTime=all.stream().filter(s->s.status==Status.DELIVERED&&s.deliveredAt!=null&&!s.deliveredAt.isAfter(s.eta)).count();
        var attention=all.stream().filter(s->!s.status.terminal()).filter(s->overdue(s)||counts.containsKey(s.id)||s.priority==Priority.CRITICAL)
            .sorted(Comparator.<Shipment>comparingInt(s->s.priority==Priority.CRITICAL?0:1).thenComparing(s->s.eta)).limit(25).map(s->view(s,counts)).toList();
        return new Dashboard(all.size(),all.stream().filter(s->!s.status.terminal()).count(),all.stream().filter(this::overdue).count(),delivered,
            counts.values().stream().mapToLong(Long::longValue).sum(),delivered==0?null:100.0*onTime/delivered,byStatus,byMode,freight,attention,clock.instant());
    }
    String csv(String q,Status status,boolean onlyOverdue) {
        var list=shipments.findAll(filter(q,status,onlyOverdue),Sort.by("createdAt").descending());
        var b=new StringBuilder("\uFEFFRastreio,Cliente,Origem,Pais origem,Destino,Pais destino,Modal,Status,Previsao UTC,Peso kg,Frete,Moeda\r\n");
        for(var s:list)b.append(String.join(",",List.of(s.tracking,s.customer.getName(),s.origin,s.originCountry,s.destination,s.destinationCountry,
            s.transportMode.name(),s.status.name(),s.eta.toString(),s.weightKg.toPlainString(),s.freightAmount.toPlainString(),s.currency).stream().map(LogisticsService::csvCell).toList())).append("\r\n");
        return b.toString();
    }
    static String csvCell(String value) {
        String v=value;String stripped=v.stripLeading();
        if(!stripped.isEmpty()&&"=+-@".indexOf(stripped.charAt(0))>=0||v.startsWith("\t")||v.startsWith("\r"))v="'"+v;
        return "\""+v.replace("\"","\"\"")+"\"";
    }
}
