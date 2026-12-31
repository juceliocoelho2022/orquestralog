package com.orquestralog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/integrations/tracking/recovery")
class TrackingRecoveryController {
    record RecoveryStatus(boolean enabled,int batchSize,long minAgeSeconds,long delayMs) {}
    private final RecoveryStatus status;
    TrackingRecoveryController(@Value("${app.tracking.recovery.enabled:false}") boolean enabled,
        @Value("${app.tracking.recovery.batch-size:20}") int batchSize,
        @Value("${app.tracking.recovery.min-age-seconds:60}") long minAgeSeconds,
        @Value("${app.tracking.recovery.delay-ms:30000}") long delayMs) {
        status=new RecoveryStatus(enabled,batchSize,minAgeSeconds,delayMs);
    }
    @GetMapping RecoveryStatus status() {return status;}
}
