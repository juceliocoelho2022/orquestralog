package com.orquestralog;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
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

@SpringBootTest(properties={"spring.datasource.url=${test.db.url:jdbc:h2:mem:orquestralog-tests;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${test.db.user:sa}","spring.datasource.password=${test.db.password:}","app.seed-demo=false","app.ai-provider=rules"})
@ActiveProfiles("demo") @AutoConfigureMockMvc
class LogisticsIntegrationTest {
    @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate jdbc;
    static final RequestPostProcessor ADMIN=user("admin").roles("ADMIN"), OPERATOR=user("operador").roles("OPERATOR"), VIEWER=user("consulta").roles("VIEWER");
    static final Instant NOW=Instant.parse("2026-12-31T12:00:00Z");
    @TestConfiguration static class Time { @Bean @Primary Clock testClock(){return Clock.fixed(NOW,ZoneOffset.UTC);} }
    String customer,carrier,driver,vehicle;
    @BeforeEach void setup() throws Exception {
        for(String table:List.of("inbound_tracking_event","agent_run","audit_entry","incident","tracking_event","shipment","vehicle","party"))jdbc.update("DELETE FROM "+table);
        customer=party("CUSTOMER","Cliente Exemplo");carrier=party("CARRIER","Transportadora Exemplo");driver=party("DRIVER","Motorista Exemplo");
        vehicle=send("/vehicles",Map.of("plate","TEST-01","model","Caminhão","capacityKg",1000,"carrierId",carrier,"active",true,"version",0),ADMIN,201).path("id").asText();
    }
    String party(String kind,String name) throws Exception {return send("/parties/"+kind,Map.of("name",name,"email","demo@example.com","country","BR","active",true,"version",0),ADMIN,201).path("id").asText();}
    JsonNode send(String path,Object body,RequestPostProcessor role,int expected) throws Exception {
        return json.readTree(mvc.perform(post("/api"+path).with(role).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body))).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }
    Map<String,Object> input() {
        var m=new LinkedHashMap<String,Object>();m.put("description","Peças industriais");m.put("customerId",customer);m.put("carrierId",carrier);m.put("driverId",driver);m.put("vehicleId",vehicle);
        m.put("origin","São Paulo");m.put("originCountry","BR");m.put("destination","Curitiba");m.put("destinationCountry","BR");m.put("transportMode","ROAD");m.put("priority","HIGH");
        m.put("eta",NOW.plus(Duration.ofDays(1)).toString());m.put("weightKg",500);m.put("freightAmount",1200.50);m.put("currency","BRL");m.put("version",0);return m;
    }
    JsonNode create() throws Exception {return send("/shipments",input(),OPERATOR,201);}
    JsonNode move(String id,String next,long version,int expected) throws Exception {return send("/shipments/"+id+"/events",Map.of("status",next,"location","Terminal de teste","note","Posição confirmada","version",version),OPERATOR,expected);}
    @Test void authenticationAndProfile() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").with(httpBasic("admin","Orquestra@Local2026"))).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/api/me").with(httpBasic("admin","incorrect"))).andExpect(status().isUnauthorized());
    }
    @Test void roleRestrictions() throws Exception {
        send("/shipments",input(),VIEWER,403);
        send("/parties/CUSTOMER",Map.of("name","Tentativa","email","a@example.com","country","BR","active",true,"version",0),OPERATOR,403);
        mvc.perform(get("/api/audit").with(VIEWER)).andExpect(status().isForbidden());
        mvc.perform(get("/api/shipments").with(VIEWER)).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shipment",Long.class)).isZero();
    }
    @Test void createPersistsEventAndAudit() throws Exception {
        var s=create();assertThat(s.path("tracking").asText()).startsWith("OLG-2026-");
        mvc.perform(get("/api/shipments/"+s.path("id").asText()).with(VIEWER)).andExpect(status().isOk()).andExpect(jsonPath("$.events.length()").value(1))
            .andExpect(jsonPath("$.shipment.customerName").value("Cliente Exemplo")).andExpect(jsonPath("$.shipment.carrierName").value("Transportadora Exemplo"))
            .andExpect(jsonPath("$.shipment.vehiclePlate").value("TEST-01"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_entry WHERE action='SHIPMENT_CREATED'",Long.class)).isEqualTo(1);
    }
    @Test void illegalTransitionRollsBack() throws Exception {
        String id=create().path("id").asText();move(id,"DELIVERED",0,409);
        assertThat(jdbc.queryForObject("SELECT status FROM shipment WHERE id=?",String.class,UUID.fromString(id))).isEqualTo("PLANNED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM tracking_event",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_entry WHERE action='SHIPMENT_EVENT'",Long.class)).isZero();
    }
    @Test void sameStatusMovementChangesVersionAndRejectsStaleWrite() throws Exception {
        String id=create().path("id").asText();var detail=move(id,"PLANNED",0,201);
        assertThat(detail.path("shipment").path("version").asLong()).isEqualTo(1);
        move(id,"PICKED_UP",0,409);
    }
    @Test void completeLifecycleAndProtectTerminalShipment() throws Exception {
        String id=create().path("id").asText();long version=0;
        for(String step:List.of("PICKED_UP","IN_TRANSIT","CUSTOMS","OUT_FOR_DELIVERY","DELIVERED")){
            var d=move(id,step,version,201);version=d.path("shipment").path("version").asLong();
        }
        move(id,"IN_TRANSIT",version,409);
        var body=input();body.put("version",version);
        mvc.perform(put("/api/shipments/"+id).with(OPERATOR).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body))).andExpect(status().isConflict());
        mvc.perform(get("/api/dashboard").with(VIEWER)).andExpect(jsonPath("$.delivered").value(1)).andExpect(jsonPath("$.onTimeRate").value(100.0));
    }
    @Test void validateNumbersCountriesAndReferences() throws Exception {
        var body=input();body.put("weightKg",-1);send("/shipments",body,OPERATOR,400);
        body=input();body.put("originCountry","ZZ");send("/shipments",body,OPERATOR,400);
        body=input();body.put("weightKg",1001);send("/shipments",body,OPERATOR,409);
        body=input();body.put("customerId",carrier);send("/shipments",body,OPERATOR,409);
        body=input();body.put("currency","ZZZ");send("/shipments",body,OPERATOR,400);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shipment",Long.class)).isZero();
    }
    @Test void rejectVehicleFromDifferentCarrierAndAirAssignments() throws Exception {
        var body=input();body.put("carrierId",party("CARRIER","Outra transportadora"));send("/shipments",body,OPERATOR,409);
        body=input();body.put("transportMode","AIR");send("/shipments",body,OPERATOR,409);
    }
    @Test void rejectInactiveCustomer() throws Exception {
        var p=json.readTree(mvc.perform(get("/api/parties/CUSTOMER").with(ADMIN)).andReturn().getResponse().getContentAsString()).get(0);
        var body=new HashMap<String,Object>();body.put("name",p.path("name").asText());body.put("email",p.path("email").asText());body.put("country","BR");body.put("active",false);body.put("version",p.path("version").asLong());
        mvc.perform(put("/api/parties/CUSTOMER/"+customer).with(ADMIN).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(body))).andExpect(status().isOk());
        send("/shipments",input(),OPERATOR,409);
    }
    @Test void lateFilterAndCurrenciesDoNotMix() throws Exception {
        var body=input();body.put("eta",NOW.minusSeconds(10).toString());send("/shipments",body,OPERATOR,201);
        body=input();body.put("currency","USD");send("/shipments",body,OPERATOR,201);
        mvc.perform(get("/api/shipments?overdue=true").with(VIEWER)).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/dashboard").with(VIEWER)).andExpect(jsonPath("$.freightByCurrency.BRL").value(1200.5)).andExpect(jsonPath("$.freightByCurrency.USD").value(1200.5)).andExpect(jsonPath("$.onTimeRate").isEmpty());
    }
    @Test void searchEscapesWildcardsAndPaginationIsBounded() throws Exception {
        create();mvc.perform(get("/api/shipments?q=%25&size=10000").with(VIEWER)).andExpect(status().isOk()).andExpect(jsonPath("$.size").value(100)).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/shipments?q=Curitiba").with(VIEWER)).andExpect(jsonPath("$.totalElements").value(1));
    }
    @Test void incidentResolutionRequiresDescriptionAndVersion() throws Exception {
        String sid=create().path("id").asText();var i=send("/incidents",Map.of("shipmentId",sid,"title","Atraso","description","Coleta atrasada","severity","HIGH"),OPERATOR,201);
        String path="/api/incidents/"+i.path("id").asText();
        mvc.perform(patch(path).with(OPERATOR).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RESOLVED\",\"version\":0}")).andExpect(status().isConflict());
        mvc.perform(patch(path).with(OPERATOR).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"RESOLVED\",\"resolution\":\"Coleta confirmada\",\"version\":0}")).andExpect(status().isOk()).andExpect(jsonPath("$.resolvedAt").isNotEmpty());
        mvc.perform(patch(path).with(OPERATOR).contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\",\"version\":0}")).andExpect(status().isConflict());
    }
    @Test void cancellationExcludesLateAndFreightTotals() throws Exception {
        var body=input();body.put("eta",NOW.minusSeconds(10).toString());String id=send("/shipments",body,OPERATOR,201).path("id").asText();move(id,"CANCELLED",0,201);
        mvc.perform(get("/api/dashboard").with(VIEWER)).andExpect(jsonPath("$.overdue").value(0)).andExpect(jsonPath("$.freightByCurrency").isEmpty());
        send("/incidents",Map.of("shipmentId",id,"title","Não permitido","description","Teste","severity","HIGH"),OPERATOR,409);
    }
    @Test void exportNeutralizesFormulasAndRespectsFilter() throws Exception {
        customer=party("CUSTOMER","=HYPERLINK(\"example.com\")");create();
        String csv=mvc.perform(get("/api/shipments/export.csv?q=Curitiba").with(VIEWER)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(csv).contains("'=HYPERLINK(\"\"example.com\"\")").contains("BRL");
    }
    @Test void assistantReadsLiveDataAndAuditsRun() throws Exception {
        var s=create();var r=send("/assistant/query",Map.of("question","Onde está "+s.path("tracking").asText()+"?"),VIEWER,200);
        assertThat(r.path("provider").asText()).isEqualTo("rules");assertThat(r.path("answer").asText()).contains("Curitiba");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM agent_run",Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM shipment",Long.class)).isEqualTo(1);
    }
    @Test void notFoundAndMalformedRequests() throws Exception {
        mvc.perform(get("/api/shipments/"+UUID.randomUUID()).with(VIEWER)).andExpect(status().isNotFound());
        mvc.perform(get("/api/shipments?status=INVALID").with(VIEWER)).andExpect(status().isBadRequest());
        send("/assistant/query",Map.of("question"," "),VIEWER,400);
    }
}
