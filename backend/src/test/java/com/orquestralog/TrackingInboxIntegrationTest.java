package com.orquestralog;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest(properties={"spring.datasource.url=${test.db.url:jdbc:h2:mem:tracking-inbox-tests;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${test.db.user:sa}","spring.datasource.password=${test.db.password:}","app.seed-demo=false","app.ai-provider=rules"})
@ActiveProfiles("demo") @AutoConfigureMockMvc
class TrackingInboxIntegrationTest {
    static final String EVENTS="/api/integrations/tracking/events";
    static final Instant NOW=Instant.parse("2026-12-31T12:00:00Z");
    static final RequestPostProcessor OPERATOR=user("operador").roles("OPERATOR"), ADMIN=user("admin").roles("ADMIN"), VIEWER=user("consulta").roles("VIEWER");
    @TestConfiguration static class Time { @Bean @Primary Clock testClock(){return Clock.fixed(NOW,ZoneOffset.UTC);} }
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    String shipmentId,tracking;
    @BeforeEach void setup() throws Exception {
        if(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_name='inbound_tracking_event'",Integer.class)>0)jdbc.update("DELETE FROM inbound_tracking_event");
        for(String table:List.of("agent_run","audit_entry","incident","tracking_event","shipment","vehicle","party"))jdbc.update("DELETE FROM "+table);
        String customer=party("CUSTOMER"),carrier=party("CARRIER");
        var input=new LinkedHashMap<String,Object>();
        input.put("description","Carga de integração");input.put("customerId",customer);input.put("carrierId",carrier);
        input.put("origin","São Paulo");input.put("originCountry","BR");input.put("destination","Curitiba");input.put("destinationCountry","BR");
        input.put("transportMode","ROAD");input.put("priority","NORMAL");input.put("eta",NOW.plusSeconds(86400).toString());
        input.put("weightKg",100);input.put("freightAmount",200);input.put("currency","BRL");input.put("version",0);
        var s=send("/api/shipments",input,OPERATOR,201);shipmentId=s.path("id").asText();tracking=s.path("tracking").asText();
    }
    String party(String kind) throws Exception {return send("/api/parties/"+kind,Map.of("name",kind+" Demo","email","demo@example.com","country","BR","active",true,"version",0),ADMIN,201).path("id").asText();}
    JsonNode send(String path,Object body,RequestPostProcessor role,int expected) throws Exception {
        return json.readTree(mvc.perform(post(path).with(role).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body)))
            .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }
    Map<String,Object> event(String key,String status,int seconds) {return new LinkedHashMap<>(Map.of("source","demo-carrier","eventId",key,"tracking",tracking,"status",status,
        "location","Terminal Curitiba","note","Posição confirmada pelo parceiro","occurredAt",NOW.plusSeconds(seconds).toString()));}
    JsonNode receive(Map<String,Object> event) throws Exception {return send(EVENTS,event,OPERATOR,201);}
    JsonNode detail() throws Exception {return json.readTree(mvc.perform(get("/api/shipments/"+shipmentId).with(VIEWER)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());}
    long count(String table) {return jdbc.queryForObject("SELECT COUNT(*) FROM "+table,Long.class);}
    @Test void appliesReceiptToShipmentWithSourceAndAudit() throws Exception {
        var receipt=receive(event("collect-1","PICKED_UP",1));
        assertThat(receipt.path("state").asText()).isEqualTo("APPLIED");assertThat(receipt.path("source").asText()).isEqualTo("DEMO-CARRIER");
        assertThat(receipt.path("attempts").asInt()).isEqualTo(1);assertThat(receipt.path("duplicate").asBoolean()).isFalse();
        var d=detail();assertThat(d.path("shipment").path("status").asText()).isEqualTo("PICKED_UP");assertThat(d.path("events").size()).isEqualTo(2);
        assertThat(d.path("events").get(0).path("source").asText()).isEqualTo("DEMO-CARRIER");assertThat(d.path("events").get(0).path("externalEventId").asText()).isEqualTo("collect-1");
        assertThat(d.path("events").get(1).path("source").asText()).isEqualTo("manual");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_entry WHERE action='TRACKING_APPLIED'",Long.class)).isEqualTo(1);
    }
    @Test void duplicateDoesNotRepeatMovementAndDifferentPayloadIsConflict() throws Exception {
        var body=event("same-key","PICKED_UP",1);var first=receive(body);var duplicate=send(EVENTS,body,OPERATOR,200);
        assertThat(duplicate.path("id").asText()).isEqualTo(first.path("id").asText());assertThat(duplicate.path("duplicate").asBoolean()).isTrue();assertThat(duplicate.path("attempts").asInt()).isEqualTo(1);
        body.put("location","Outro local");send(EVENTS,body,OPERATOR,409);
        assertThat(count("inbound_tracking_event")).isEqualTo(1);assertThat(count("tracking_event")).isEqualTo(2);
    }
    @Test void sourcesHaveIndependentKeys() throws Exception {
        receive(event("key","PICKED_UP",1));var other=event("key","IN_TRANSIT",2);other.put("source","another-carrier");receive(other);
        assertThat(count("inbound_tracking_event")).isEqualTo(2);assertThat(detail().path("shipment").path("status").asText()).isEqualTo("IN_TRANSIT");
    }
    @Test void unknownTrackingIsPersistedAsRejected() throws Exception {
        var body=event("unknown","PICKED_UP",1);body.put("tracking","OLG-NOT-FOUND");var receipt=receive(body);
        assertThat(receipt.path("state").asText()).isEqualTo("REJECTED");assertThat(receipt.path("reason").asText()).isNotBlank();assertThat(count("inbound_tracking_event")).isEqualTo(1);assertThat(count("tracking_event")).isEqualTo(1);
    }
    @Test void rejectedDuplicateDoesNotAutomaticallyRetry() throws Exception {
        var body=event("late-step","IN_TRANSIT",2);assertThat(receive(body).path("state").asText()).isEqualTo("REJECTED");
        assertThat(send(EVENTS,body,OPERATOR,200).path("attempts").asInt()).isEqualTo(1);assertThat(detail().path("shipment").path("status").asText()).isEqualTo("PLANNED");
    }
    @Test void retryAppliesAfterMissingPredecessorArrives() throws Exception {
        var rejected=receive(event("in-transit","IN_TRANSIT",2));assertThat(rejected.path("state").asText()).isEqualTo("REJECTED");receive(event("collected","PICKED_UP",1));
        var retried=send(EVENTS+"/"+rejected.path("id").asText()+"/retry",Map.of(),OPERATOR,200);
        assertThat(retried.path("state").asText()).isEqualTo("APPLIED");assertThat(retried.path("attempts").asInt()).isEqualTo(2);assertThat(retried.path("reason").isNull()).isTrue();
        assertThat(count("tracking_event")).isEqualTo(3);assertThat(detail().path("shipment").path("status").asText()).isEqualTo("IN_TRANSIT");
    }
    @Test void appliedRetryIsIdempotent() throws Exception {
        var first=receive(event("already-applied","PICKED_UP",1));var retry=send(EVENTS+"/"+first.path("id").asText()+"/retry",Map.of(),ADMIN,200);
        assertThat(retry.path("attempts").asInt()).isEqualTo(1);assertThat(count("tracking_event")).isEqualTo(2);
    }
    @Test void outOfOrderDoesNotRewindShipment() throws Exception {
        receive(event("pickup","PICKED_UP",10));assertThat(receive(event("old-transit","IN_TRANSIT",9)).path("state").asText()).isEqualTo("REJECTED");
        assertThat(detail().path("shipment").path("status").asText()).isEqualTo("PICKED_UP");assertThat(count("tracking_event")).isEqualTo(2);
    }
    @Test void futureTimestampAndTerminalShipmentAreProtected() throws Exception {
        assertThat(receive(event("future","PICKED_UP",301)).path("state").asText()).isEqualTo("REJECTED");receive(event("cancel","CANCELLED",1));
        assertThat(receive(event("after-cancel","PICKED_UP",2)).path("state").asText()).isEqualTo("REJECTED");assertThat(count("tracking_event")).isEqualTo(2);
    }
    @Test void confirmedDeliveryUsesSourceTimestamp() throws Exception {
        receive(event("one","PICKED_UP",1));receive(event("two","IN_TRANSIT",2));receive(event("three","OUT_FOR_DELIVERY",3));receive(event("four","DELIVERED",4));
        assertThat(detail().path("shipment").path("deliveredAt").asText()).isEqualTo("2026-12-31T12:00:04Z");
        mvc.perform(get("/api/dashboard").with(VIEWER)).andExpect(jsonPath("$.onTimeRate").value(100.0));
    }
    @Test void validatesBoundaryAndPreservesDatabase() throws Exception {
        var body=event("invalid","PICKED_UP",1);body.put("eventId"," ");send(EVENTS,body,OPERATOR,400);
        body=event("invalid","NOT_A_STATUS",1);send(EVENTS,body,OPERATOR,400);
        body=event("invalid","PICKED_UP",1);body.put("source","invalid source!");send(EVENTS,body,OPERATOR,400);
        body=event("invalid","PICKED_UP",1);body.put("note","x".repeat(1001));send(EVENTS,body,OPERATOR,400);assertThat(count("inbound_tracking_event")).isZero();
    }
    @Test void authorizationProtectsWritesAndAllowsReading() throws Exception {
        mvc.perform(get(EVENTS)).andExpect(status().isUnauthorized());send(EVENTS,event("denied","PICKED_UP",1),VIEWER,403);mvc.perform(get(EVENTS).with(VIEWER)).andExpect(status().isOk());
        var row=receive(event("retry-denied","IN_TRANSIT",1));send(EVENTS+"/"+row.path("id").asText()+"/retry",Map.of(),VIEWER,403);assertThat(count("tracking_event")).isEqualTo(1);
    }
    @Test void filteredPaginationAndSummaryCountStates() throws Exception {
        receive(event("ok","PICKED_UP",1));receive(event("reject","DELIVERED",2));
        mvc.perform(get(EVENTS+"?state=REJECTED&q="+tracking+"&size=999").with(VIEWER)).andExpect(status().isOk()).andExpect(jsonPath("$.size").value(100))
            .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].state").value("REJECTED"));
        mvc.perform(get(EVENTS+"?q=%25").with(VIEWER)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/integrations/tracking/summary").with(VIEWER)).andExpect(jsonPath("$.total").value(2)).andExpect(jsonPath("$.applied").value(1))
            .andExpect(jsonPath("$.rejected").value(1)).andExpect(jsonPath("$.pending").value(0));
    }
    @Test void concurrentDuplicateDeliveriesApplyExactlyOnce() throws Exception {
        var body=event("concurrent-key","PICKED_UP",1);var start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(4)) {
            List<Future<JsonNode>> work=new ArrayList<>();for(int n=0;n<4;n++)work.add(pool.submit(()->{start.await();
                var r=mvc.perform(post(EVENTS).with(user("operador").roles("OPERATOR")).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body))).andReturn().getResponse();
                assertThat(r.getStatus()).isIn(200,201);return json.readTree(r.getContentAsString());}));
            start.countDown();Set<String> ids=new HashSet<>();for(var result:work)ids.add(result.get(20,TimeUnit.SECONDS).path("id").asText());assertThat(ids).hasSize(1);
        }
        assertThat(count("inbound_tracking_event")).isEqualTo(1);assertThat(count("tracking_event")).isEqualTo(2);assertThat(detail().path("shipment").path("version").asLong()).isEqualTo(1);
    }
    @Test void missingReceiptAndInvalidFilterReturnClientErrors() throws Exception {
        send(EVENTS+"/"+UUID.randomUUID()+"/retry",Map.of(),ADMIN,404);mvc.perform(get(EVENTS+"?state=UNKNOWN").with(VIEWER)).andExpect(status().isBadRequest());
    }
    @Test void subMicrosecondTimestampsRemainIdempotentAfterPersistence() throws Exception {
        var body=event("precision","PICKED_UP",1);body.put("occurredAt","2026-12-31T12:00:01.123456789Z");
        receive(body);assertThat(send(EVENTS,body,OPERATOR,200).path("duplicate").asBoolean()).isTrue();
        assertThat(count("tracking_event")).isEqualTo(2);
    }
    @Test void pendingReceiptCanRecoverAfterInterruptedProcessing() throws Exception {
        var id=UUID.randomUUID();
        jdbc.update("INSERT INTO inbound_tracking_event (id,version,source,event_key,tracking,status,location,note,occurred_at,received_at,state,attempts) VALUES (?,0,?,?,?,?,?,?,?,?,?,0)",
            id,"RECOVERY-DEMO","pending",tracking,"PICKED_UP","Terminal","Recebido antes da interrupção",java.sql.Timestamp.from(NOW.plusSeconds(1)),java.sql.Timestamp.from(NOW),"PENDING");
        var recovered=send(EVENTS+"/"+id+"/retry",Map.of(),OPERATOR,200);
        assertThat(recovered.path("state").asText()).isEqualTo("APPLIED");assertThat(recovered.path("attempts").asInt()).isEqualTo(1);
        assertThat(count("tracking_event")).isEqualTo(2);
    }

}
