package com.orquestralog;

import static org.assertj.core.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:orquestralog-seed-tests;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "app.seed-demo=true","app.ai-provider=rules"})
@ActiveProfiles("demo")
class DemoDataTest {
    @Autowired DemoData demo; @Autowired ShipmentRepository shipments; @Autowired PartyRepository parties;
    @Autowired LogisticsService logistics;
    @Test void demoStartsWithConsistentDataAndDoesNotDuplicateOnRestart() {
        assertThat(shipments.count()).isEqualTo(12);assertThat(parties.count()).isEqualTo(8);
        assertThat(logistics.dashboard().openIncidents()).isEqualTo(3);
        assertThat(logistics.dashboard().attention()).allSatisfy(s->{assertThat(s.customerName()).isNotBlank();assertThat(s.customerId()).isNotNull();});
        demo.run();assertThat(shipments.count()).isEqualTo(12);
    }
}
