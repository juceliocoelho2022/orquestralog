package com.orquestralog;

import java.time.Clock;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.orquestralog.Api.*;

@Service @Transactional
class AuditService {
    private final AuditRepository audit; private final AgentRunRepository runs; private final Clock clock;
    AuditService(AuditRepository audit, AgentRunRepository runs, Clock clock) {
        this.audit=audit; this.runs=runs; this.clock=clock;
    }
    static String actor() {
        var a=SecurityContextHolder.getContext().getAuthentication(); return a==null?"system":a.getName();
    }
    void record(String action, Object id, String detail) {
        var e=new AuditEntry(); e.actor=actor(); e.action=action; e.entityId=String.valueOf(id);
        e.detail=detail.length()>2000?detail.substring(0,2000):detail; e.occurredAt=clock.instant(); audit.save(e);
    }
    UUID saveRun(String question, String provider, String answer, String tools) {
        var r=new AgentRun(); r.actor=actor(); r.question=question; r.provider=provider;
        r.answer=answer; r.tools=tools; r.createdAt=clock.instant(); runs.save(r);
        record("AGENT_QUERY",r.id,provider); return r.id;
    }
    @Transactional(readOnly=true)
    PageView<AuditView> list(int page,int size) {
        var p=audit.findAll(PageRequest.of(Math.max(0,page),Math.clamp(size,1,100),Sort.by("occurredAt").descending()));
        return new PageView<>(p.map(e->new AuditView(e.id,e.actor,e.action,e.entityId,e.detail,e.occurredAt)).getContent(),
            p.getTotalElements(),p.getTotalPages(),p.getNumber(),p.getSize());
    }
}
