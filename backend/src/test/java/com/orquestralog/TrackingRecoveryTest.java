package com.orquestralog;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import com.orquestralog.Domain.*;
import com.orquestralog.Api.*;
import java.math.BigDecimal;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.context.ApplicationContext;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties={
    "spring.datasource.url=${test.db.url:jdbc:h2:mem:recovery-tests;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${test.db.user:sa}","spring.datasource.password=${test.db.password:}",
    "app.seed-demo=false","app.ai-provider=rules","app.tracking.recovery.enabled=false"})
@ActiveProfiles("demo") @AutoConfigureMockMvc
class TrackingRecoveryTest {
    @Autowired InboundTrackingRepository repository;
    @Autowired TrackingInboxService inbox;
    @Autowired JdbcTemplate jdbc;
    @Autowired LogisticsService logistics;
    @Autowired ApplicationContext context;
    @Autowired MockMvc mvc;
    static final Instant NOW=Instant.parse("2026-12-31T12:00:00Z");
    @TestConfiguration static class Time { @Bean @Primary Clock testClock(){return Clock.fixed(NOW,ZoneOffset.UTC);} }
    TrackingRecoveryJob job;
    @BeforeEach void setup() {
        for(String table:List.of("inbound_tracking_event","agent_run","audit_entry","incident","tracking_event","shipment","vehicle","party"))jdbc.update("DELETE FROM "+table);
        job=new TrackingRecoveryJob(repository,inbox,Clock.fixed(NOW,ZoneOffset.UTC),2,60);
    }
    UUID receipt(String state,int age,int attempts) {
        var id=UUID.randomUUID();
        jdbc.update("INSERT INTO inbound_tracking_event (id,version,source,event_key,tracking,status,location,note,occurred_at,received_at,state,attempts) VALUES (?,0,?,?,?,?,?,?,?,?,?,?)",
            id,"RECOVERY",id.toString(),"OLG-MISSING","PICKED_UP","Terminal","Validar recuperação",Timestamp.from(NOW),Timestamp.from(NOW.minusSeconds(age)),state,attempts);
        return id;
    }
    String state(UUID id) {return jdbc.queryForObject("SELECT state FROM inbound_tracking_event WHERE id=?",String.class,id);}
    int attempts(UUID id) {return jdbc.queryForObject("SELECT attempts FROM inbound_tracking_event WHERE id=?",Integer.class,id);}
    @Test void oldPendingIsAttemptedAndBusinessRejectionIsPreserved() {
        var id=receipt("PENDING",120,0);job.run();
        assertThat(state(id)).isEqualTo("REJECTED");assertThat(attempts(id)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_entry WHERE action='TRACKING_RECOVERED'",Integer.class)).isEqualTo(1);
        job.run();assertThat(attempts(id)).isEqualTo(1);
    }
    @Test void freshPendingIsNotStolenFromCurrentRequest() {
        var id=receipt("PENDING",30,0);job.run();assertThat(state(id)).isEqualTo("PENDING");assertThat(attempts(id)).isZero();
    }
    @Test void rejectedAndAppliedAreNeverSelected() {
        var rejected=receipt("REJECTED",120,2);var applied=receipt("APPLIED",120,1);job.run();
        assertThat(attempts(rejected)).isEqualTo(2);assertThat(attempts(applied)).isEqualTo(1);
    }
    @Test void batchIsBoundedAndNextPassContinues() {
        for(int n=0;n<3;n++)receipt("PENDING",120+n,0);
        job.run();assertThat(repository.countByState(InboundState.PENDING)).isEqualTo(1);
        assertThat(repository.countByState(InboundState.REJECTED)).isEqualTo(2);
        job.run();assertThat(repository.countByState(InboundState.PENDING)).isZero();
    }
    @Test void stateIsRecheckedInsideProcessingTransaction() {
        var id=receipt("REJECTED",120,3);inbox.recoverPending(id);
        assertThat(state(id)).isEqualTo("REJECTED");assertThat(attempts(id)).isEqualTo(3);
    }
    @Test void concurrentRecoveryDoesNotRepeatAttemptAfterStateChanges() throws Exception {
        var id=receipt("PENDING",120,0);var start=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var a=pool.submit(()->{start.await();return inbox.recoverPending(id);});
            var b=pool.submit(()->{start.await();return inbox.recoverPending(id);});
            start.countDown();a.get(15,TimeUnit.SECONDS);b.get(15,TimeUnit.SECONDS);
        }
        assertThat(state(id)).isEqualTo("REJECTED");assertThat(attempts(id)).isEqualTo(1);
    }
    @Test void invalidConfigurationFailsBeforeRunning() {
        assertThatIllegalArgumentException().isThrownBy(()->new TrackingRecoveryJob(repository,inbox,Clock.systemUTC(),0,60));
        assertThatIllegalArgumentException().isThrownBy(()->new TrackingRecoveryJob(repository,inbox,Clock.systemUTC(),101,60));
        assertThatIllegalArgumentException().isThrownBy(()->new TrackingRecoveryJob(repository,inbox,Clock.systemUTC(),2,0));
    }
    @Test void recoveryIsDisabledUnlessExplicitlyEnabled() {
        assertThat(context.getBeansOfType(TrackingRecoveryJob.class)).isEmpty();
    }
    @Test void recoversValidShipmentAndDoesNotDuplicateItsMovement() {
        var customer=logistics.saveParty(PartyKind.CUSTOMER,null,new PartyInput("Cliente","customer@example.com","BR",true,0));
        var carrier=logistics.saveParty(PartyKind.CARRIER,null,new PartyInput("Parceiro","carrier@example.com","BR",true,0));
        var shipment=logistics.saveShipment(null,new ShipmentInput("Carga de recuperação",customer.id(),carrier.id(),null,null,
            "São Paulo","BR","Curitiba","BR",Mode.ROAD,Priority.NORMAL,NOW.plusSeconds(3600),BigDecimal.TEN,BigDecimal.TEN,"BRL",0));
        var id=receipt("PENDING",120,0);jdbc.update("UPDATE inbound_tracking_event SET tracking=? WHERE id=?",shipment.tracking(),id);
        job.run();job.run();
        assertThat(state(id)).isEqualTo("APPLIED");assertThat(attempts(id)).isEqualTo(1);
        var detail=logistics.detail(shipment.id());assertThat(detail.shipment().status()).isEqualTo(Status.PICKED_UP);
        assertThat(detail.events()).hasSize(2);
    }

    @Test void viewerCanReadRecoveryConfigurationWithoutSecrets() throws Exception {
        mvc.perform(get("/api/integrations/tracking/recovery").with(user("consulta").roles("VIEWER")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false))
            .andExpect(jsonPath("$.batchSize").value(20)).andExpect(jsonPath("$.minAgeSeconds").value(60))
            .andExpect(jsonPath("$.delayMs").value(30000)).andExpect(jsonPath("$.password").doesNotExist());
    }
    @Test void recoveryConfigurationRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/integrations/tracking/recovery")).andExpect(status().isUnauthorized());
    }

}
