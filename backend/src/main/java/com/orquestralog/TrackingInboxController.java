package com.orquestralog;

import com.orquestralog.Api.*;
import com.orquestralog.Domain.InboundState;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/integrations/tracking")
class TrackingInboxController {
    private final TrackingInboxService inbox;
    TrackingInboxController(TrackingInboxService inbox) {this.inbox=inbox;}
    @GetMapping("/events") PageView<InboundTrackingView> events(@RequestParam(defaultValue="") String q,
        @RequestParam(required=false) InboundState state,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        return inbox.list(q,state,page,size);
    }
    @GetMapping("/summary") InboundTrackingSummary summary() {return inbox.summary();}
    @PostMapping(value="/events",consumes=MediaType.APPLICATION_JSON_VALUE) @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    ResponseEntity<InboundTrackingView> receive(@Valid @RequestBody InboundTrackingInput input) {
        var receipt=inbox.receive(input);return ResponseEntity.status(receipt.duplicate()?HttpStatus.OK:HttpStatus.CREATED).body(receipt);
    }
    @PostMapping("/events/{id}/retry") @PreAuthorize("hasAnyRole('ADMIN','OPERATOR')")
    InboundTrackingView retry(@PathVariable UUID id) {return inbox.retry(id);}
}
