package com.orquestralog;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.orquestralog.Domain.*;

@Component
class DemoData implements CommandLineRunner {
    final PartyRepository parties; final VehicleRepository vehicles; final ShipmentRepository shipments;
    final TrackingRepository events; final IncidentRepository incidents; final AuditService audit; final Clock clock; final boolean enabled;
    DemoData(PartyRepository parties,VehicleRepository vehicles,ShipmentRepository shipments,TrackingRepository events,
        IncidentRepository incidents,AuditService audit,Clock clock,@Value("${app.seed-demo}") boolean enabled) {
        this.parties=parties;this.vehicles=vehicles;this.shipments=shipments;this.events=events;
        this.incidents=incidents;this.audit=audit;this.clock=clock;this.enabled=enabled;
    }
    @Override @Transactional public void run(String...args) {
        if(!enabled||parties.count()>0||shipments.count()>0)return;
        var customers=List.of(party(PartyKind.CUSTOMER,"Aurora Comércio Global","BR"),party(PartyKind.CUSTOMER,"Nordlicht Components","DE"),party(PartyKind.CUSTOMER,"Pacific Retail","US"));
        var carriers=List.of(party(PartyKind.CARRIER,"Atlas Transportes Demo","BR"),party(PartyKind.CARRIER,"Blue Ocean Demo","NL"),party(PartyKind.CARRIER,"Skybridge Cargo Demo","US"));
        var drivers=List.of(party(PartyKind.DRIVER,"Marcos Oliveira (demo)","BR"),party(PartyKind.DRIVER,"Ana Santos (demo)","BR"));
        var vehicle=new Vehicle();vehicle.plate="DEMO-001";vehicle.model="Caminhão 3 eixos";vehicle.capacityKg=new BigDecimal("18000.00");vehicle.carrier=carriers.getFirst();vehicles.save(vehicle);
        String[][] routes={{"São Paulo","BR","Frankfurt","DE"},{"Santos","BR","Roterdã","NL"},{"Campinas","BR","Miami","US"},
            {"São Paulo","BR","Curitiba","BR"},{"Xangai","CN","Santos","BR"},{"Lisboa","PT","São Paulo","BR"},
            {"Guarulhos","BR","Cidade do México","MX"},{"Curitiba","BR","Buenos Aires","AR"},{"Hamburgo","DE","Santos","BR"},
            {"São Paulo","BR","Belo Horizonte","BR"},{"Miami","US","Campinas","BR"},{"Santos","BR","Antuérpia","BE"}};
        Status[] statuses={Status.IN_TRANSIT,Status.CUSTOMS,Status.IN_TRANSIT,Status.OUT_FOR_DELIVERY,Status.PICKED_UP,Status.DELIVERED,
            Status.PLANNED,Status.IN_TRANSIT,Status.DELIVERED,Status.CANCELLED,Status.CUSTOMS,Status.PLANNED};
        Instant now=clock.instant();
        for(int n=0;n<routes.length;n++) {
            var x=new Shipment();x.tracking="OLG-"+Year.now(clock)+"-"+String.format("%08d",n+1);x.description=List.of("Componentes industriais","Equipamentos eletrônicos","Produtos de varejo").get(n%3);
            x.customer=customers.get(n%3);x.transportMode=n%3==0?Mode.ROAD:n%3==1?Mode.SEA:Mode.AIR;
            if(n==0)x.transportMode=Mode.AIR;
            x.carrier=carriers.get(x.transportMode==Mode.ROAD?0:x.transportMode==Mode.SEA?1:2);
            if(x.transportMode==Mode.ROAD){x.vehicle=vehicle;x.driver=drivers.get(n%2);}
            x.origin=routes[n][0];x.originCountry=routes[n][1];x.destination=routes[n][2];x.destinationCountry=routes[n][3];
            x.status=statuses[n];x.priority=n==0?Priority.CRITICAL:n%4==0?Priority.HIGH:Priority.NORMAL;
            x.createdAt=now.minus(Duration.ofDays(8-n%5));x.eta=now.plus(Duration.ofHours(n<3?-12*(n+1):12*(n+1)));
            if(x.status==Status.DELIVERED){x.deliveredAt=now.minus(Duration.ofHours(8));x.eta=n==5?now.minus(Duration.ofHours(12)):now.minus(Duration.ofHours(4));}
            x.weightKg=new BigDecimal(250+n*140);x.freightAmount=new BigDecimal(1800+n*375);x.currency=n%3==0?"BRL":n%3==1?"EUR":"USD";
            shipments.save(x);
            var e=new TrackingEvent();e.shipment=x;e.status=Status.PLANNED;e.location=x.origin;e.note="Cadastro de demonstração.";e.actor="system";e.occurredAt=x.createdAt;events.save(e);
            if(x.status!=Status.PLANNED){var last=new TrackingEvent();last.shipment=x;last.status=x.status;last.location=x.status==Status.DELIVERED?x.destination:x.origin;
                last.note="Posição de demonstração; não representa rastreamento real.";last.actor="system";last.occurredAt=now.minus(Duration.ofHours(2+n));events.save(last);}
            if(n<3){var i=new Incident();i.shipment=x;i.title=List.of("Conexão de embarque em risco","Conferência documental pendente","Coleta realizada após o previsto").get(n);
                i.description="Ocorrência fictícia para explorar o fluxo de atendimento.";i.severity=n==0?Severity.CRITICAL:Severity.HIGH;i.createdAt=now.minus(Duration.ofHours(3+n));incidents.save(i);}
        }
        audit.record("DEMO_SEEDED","system","Dados fictícios iniciais criados.");
    }
    private Party party(PartyKind kind,String name,String country){var p=new Party();p.kind=kind;p.name=name;p.country=country;
        p.email="demo-"+p.id.toString().substring(0,8)+"@example.com";p.createdAt=clock.instant();return parties.save(p);}
}
