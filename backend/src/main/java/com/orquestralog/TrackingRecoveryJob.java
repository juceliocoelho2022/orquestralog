package com.orquestralog;

import com.orquestralog.Domain.InboundState;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnProperty(name="app.tracking.recovery.enabled", havingValue="true")
class TrackingRecoveryJob {
    private static final Logger log=LoggerFactory.getLogger(TrackingRecoveryJob.class);
    private final InboundTrackingRepository repository;
    private final TrackingInboxService inbox;
    private final Clock clock;
    private final int batchSize;
    private final long minAgeSeconds;

    TrackingRecoveryJob(InboundTrackingRepository repository, TrackingInboxService inbox, Clock clock,
        @Value("${app.tracking.recovery.batch-size:20}") int batchSize,
        @Value("${app.tracking.recovery.min-age-seconds:60}") long minAgeSeconds) {
        if(batchSize<1 || batchSize>100 || minAgeSeconds<1 || minAgeSeconds>86400)
            throw new IllegalArgumentException("Recuperação: lote entre 1 e 100; idade mínima entre 1 e 86400 segundos.");
        this.repository=repository;this.inbox=inbox;this.clock=clock;
        this.batchSize=batchSize;this.minAgeSeconds=minAgeSeconds;
    }

    @Scheduled(fixedDelayString="${app.tracking.recovery.delay-ms:30000}",
        initialDelayString="${app.tracking.recovery.initial-delay-ms:30000}")
    void run() {
        var cutoff=clock.instant().minusSeconds(minAgeSeconds);
        var page=repository.findAll((root,query,cb)->cb.and(
            cb.equal(root.get("state"),InboundState.PENDING),
            cb.lessThanOrEqualTo(root.get("receivedAt"),cutoff)),
            PageRequest.of(0,batchSize,Sort.by("receivedAt").and(Sort.by("id"))));
        // Only identifiers cross transaction boundaries. Processing rechecks the state under its database lock.
        for(UUID id:page.getContent().stream().map(row->row.id).toList()) {
            try { inbox.recoverPending(id); }
            catch(RuntimeException failure) { log.warn("Falha ao recuperar evento pendente {}. Nova passagem poderá tentar novamente.",id,failure); }
        }
    }
}
