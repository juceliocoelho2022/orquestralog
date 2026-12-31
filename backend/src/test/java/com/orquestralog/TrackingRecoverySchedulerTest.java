package com.orquestralog;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.awaitility.Awaitility.await;
import java.sql.Timestamp;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties={
    "spring.datasource.url=${test.db.url:jdbc:h2:mem:recovery-scheduler-tests;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${test.db.user:sa}","spring.datasource.password=${test.db.password:}",
    "app.seed-demo=false","app.ai-provider=rules","app.tracking.recovery.enabled=true",
    "app.tracking.recovery.delay-ms=100","app.tracking.recovery.initial-delay-ms=100",
    "app.tracking.recovery.batch-size=1","app.tracking.recovery.min-age-seconds=1"})
@AutoConfigureMockMvc @ActiveProfiles("demo") @DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_CLASS)
class TrackingRecoverySchedulerTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Test void explicitlyEnabledSchedulerProcessesPendingWithoutManualInvocation() throws Exception {
        mvc.perform(get("/api/integrations/tracking/recovery").with(user("consulta").roles("VIEWER")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true))
            .andExpect(jsonPath("$.batchSize").value(1)).andExpect(jsonPath("$.delayMs").value(100));
        var id=UUID.randomUUID();var now=Instant.now();
        jdbc.update("INSERT INTO inbound_tracking_event (id,version,source,event_key,tracking,status,location,note,occurred_at,received_at,state,attempts) VALUES (?,0,?,?,?,?,?,?,?,?,?,0)",
            id,"SCHEDULED",id.toString(),"OLG-MISSING","PICKED_UP","Terminal","Agendamento real",Timestamp.from(now.minusSeconds(120)),Timestamp.from(now.minusSeconds(120)),"PENDING");
        await().atMost(Duration.ofSeconds(5)).untilAsserted(()->{
            assertThat(jdbc.queryForObject("SELECT state FROM inbound_tracking_event WHERE id=?",String.class,id)).isEqualTo("REJECTED");
            assertThat(jdbc.queryForObject("SELECT attempts FROM inbound_tracking_event WHERE id=?",Integer.class,id)).isEqualTo(1);
        });
    }
}
