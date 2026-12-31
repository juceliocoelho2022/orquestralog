package com.orquestralog;

import com.orquestralog.Api.*;
import com.orquestralog.Domain.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import jakarta.persistence.criteria.Predicate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

/** Registration commits before processing, so rejected and interrupted deliveries remain recoverable. */
@Service
class TrackingInboxService {
    private final InboundTrackingRepository inbox;
    private final ShipmentRepository shipments;
    private final TrackingRepository events;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate tx;
    TrackingInboxService(InboundTrackingRepository inbox,ShipmentRepository shipments,TrackingRepository events,
        AuditService audit,Clock clock,PlatformTransactionManager manager) {
        this.inbox=inbox;this.shipments=shipments;this.events=events;this.audit=audit;this.clock=clock;tx=new TransactionTemplate(manager);
    }
    private record Registration(UUID id,boolean created) {}
    private InboundTrackingEvent canonical(InboundTrackingInput input) {
        var e=new InboundTrackingEvent();e.source=input.source().trim().toUpperCase(Locale.ROOT);e.eventKey=input.eventId().trim();
        e.tracking=input.tracking().trim().toUpperCase(Locale.ROOT);e.status=input.status();e.location=input.location().trim();e.note=input.note().trim();
        // H2 and PostgreSQL persist timestamps at microsecond precision. Normalize before comparing immutable payloads.
        e.occurredAt=input.occurredAt().truncatedTo(ChronoUnit.MICROS);e.receivedAt=clock.instant();return e;
    }
    private Registration existing(InboundTrackingEvent saved,InboundTrackingEvent input) {
        boolean same=saved.tracking.equals(input.tracking)&&saved.status==input.status&&saved.location.equals(input.location)
            &&saved.note.equals(input.note)&&saved.occurredAt.equals(input.occurredAt);
        if(!same)throw new ResponseStatusException(HttpStatus.CONFLICT,"A origem e o identificador já foram usados com outro conteúdo. O evento original foi preservado.");
        return new Registration(saved.id,false);
    }
    InboundTrackingView receive(InboundTrackingInput input) {
        var candidate=canonical(input);Registration registration;
        try {
            registration=tx.execute(ignored->{
                var found=inbox.findBySourceAndEventKey(candidate.source,candidate.eventKey);
                if(found.isPresent())return existing(found.get(),candidate);
                inbox.saveAndFlush(candidate);audit.record("TRACKING_RECEIVED",candidate.id,candidate.source+" | "+candidate.eventKey+" | "+candidate.tracking);
                return new Registration(candidate.id,true);
            });
        } catch(DataIntegrityViolationException collision) {
            // A concurrent delivery may have committed the same unique key. Re-read outside the failed transaction.
            registration=tx.execute(ignored->inbox.findBySourceAndEventKey(candidate.source,candidate.eventKey)
                .map(saved->existing(saved,candidate)).orElseThrow(()->collision));
        }
        if(registration==null)throw new IllegalStateException("Registro do evento não concluído.");
        if(registration.created())return process(registration.id(),false);
        UUID id=registration.id();return tx.execute(ignored->view(inbox.findById(id).orElseThrow(LogisticsService::missing),true));
    }
    InboundTrackingView retry(UUID id) {return process(id,true);}
    InboundTrackingView recoverPending(UUID id) {return process(id,false,true);}
    private InboundTrackingView process(UUID id,boolean retry) {return process(id,retry,false);}
    private InboundTrackingView process(UUID id,boolean retry,boolean pendingOnly) {
        return tx.execute(ignored->{
            var row=inbox.lockById(id).orElseThrow(LogisticsService::missing);
            if(row.state==InboundState.APPLIED || (pendingOnly && row.state!=InboundState.PENDING))return view(row,true);
            if(pendingOnly)audit.record("TRACKING_RECOVERED",row.id,"Recuperação automática de recebimento pendente.");
            row.attempts++;row.processedAt=clock.instant();
            if(retry)audit.record("TRACKING_RETRIED",row.id,"Tentativa "+row.attempts);
            if(row.occurredAt.isAfter(clock.instant().plusSeconds(300)))return reject(row,"Horário do evento está mais de cinco minutos no futuro.");
            var found=shipments.lockByTracking(row.tracking);
            if(found.isEmpty())return reject(row,"Rastreio não encontrado. Confira o código ou cadastre a carga antes de reprocessar.");
            var shipment=found.get();
            var latest=events.findFirstByShipmentIdOrderByOccurredAtDesc(shipment.id);
            if(latest.isPresent()&&row.occurredAt.isBefore(latest.get().occurredAt))return reject(row,"Evento anterior à última movimentação confirmada. O histórico foi preservado.");
            if(!shipment.status.canMoveTo(row.status))return reject(row,"Transição não permitida: "+shipment.status+" → "+row.status+". Confira as etapas anteriores.");
            var previous=shipment.status;shipment.status=row.status;shipment.eventSequence++;
            if(row.status==Status.DELIVERED)shipment.deliveredAt=row.occurredAt;
            var movement=new TrackingEvent();movement.shipment=shipment;movement.status=row.status;movement.location=row.location;
            movement.note=row.note;movement.actor=AuditService.actor();movement.occurredAt=row.occurredAt;
            movement.source=row.source;movement.externalEventId=row.eventKey;events.save(movement);
            row.state=InboundState.APPLIED;row.reason=null;row.appliedEventId=movement.id;
            audit.record("TRACKING_APPLIED",row.id,row.source+" | "+row.tracking+" | "+previous+" → "+row.status);
            // Movement, shipment update, receipt and audit commit atomically under row locks.
            return view(row,false);
        });
    }
    private InboundTrackingView reject(InboundTrackingEvent row,String reason) {
        row.state=InboundState.REJECTED;row.reason=reason;audit.record("TRACKING_REJECTED",row.id,reason);return view(row,false);
    }
    private InboundTrackingView view(InboundTrackingEvent e,boolean duplicate) {
        return new InboundTrackingView(e.id,e.source,e.eventKey,e.tracking,e.status,e.location,e.note,e.occurredAt,
            e.receivedAt,e.processedAt,e.state,e.reason,e.attempts,duplicate);
    }
    PageView<InboundTrackingView> list(String q,InboundState state,int page,int size) {
        return tx.execute(ignored->{
            Specification<InboundTrackingEvent> filter=(root,query,cb)->{
                var predicates=new ArrayList<Predicate>();
                if(state!=null)predicates.add(cb.equal(root.get("state"),state));
                if(q!=null&&!q.isBlank()) {
                    String term="%"+q.trim().toUpperCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";
                    predicates.add(cb.or(cb.like(cb.upper(root.get("tracking")),term,'\\'),cb.like(cb.upper(root.get("source")),term,'\\'),cb.like(cb.upper(root.get("eventKey")),term,'\\')));
                }
                return cb.and(predicates.toArray(Predicate[]::new));
            };
            var result=inbox.findAll(filter,PageRequest.of(Math.max(0,page),Math.clamp(size,1,100),Sort.by(Sort.Order.desc("receivedAt"),Sort.Order.desc("id"))));
            return new PageView<>(result.map(e->view(e,false)).getContent(),result.getTotalElements(),result.getTotalPages(),result.getNumber(),result.getSize());
        });
    }
    InboundTrackingSummary summary() {
        return tx.execute(ignored->{long applied=inbox.countByState(InboundState.APPLIED),rejected=inbox.countByState(InboundState.REJECTED),pending=inbox.countByState(InboundState.PENDING);
            return new InboundTrackingSummary(applied+rejected+pending,applied,rejected,pending);});
    }
}
