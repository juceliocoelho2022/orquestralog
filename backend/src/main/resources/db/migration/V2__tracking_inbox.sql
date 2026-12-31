ALTER TABLE tracking_event ADD COLUMN source VARCHAR(64) NOT NULL DEFAULT 'manual';
ALTER TABLE tracking_event ADD COLUMN external_event_id VARCHAR(120);
CREATE TABLE inbound_tracking_event (
 id UUID PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 source VARCHAR(64) NOT NULL, event_key VARCHAR(120) NOT NULL,
 tracking VARCHAR(40) NOT NULL, status VARCHAR(30) NOT NULL,
 location VARCHAR(160) NOT NULL, note VARCHAR(1000) NOT NULL,
 occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
 received_at TIMESTAMP WITH TIME ZONE NOT NULL, processed_at TIMESTAMP WITH TIME ZONE,
 state VARCHAR(20) NOT NULL, reason VARCHAR(1000), attempts INTEGER NOT NULL DEFAULT 0,
 applied_event_id UUID REFERENCES tracking_event(id),
 CONSTRAINT uq_inbound_tracking_source_key UNIQUE(source,event_key),
 CONSTRAINT ck_inbound_tracking_state CHECK(state IN ('PENDING','APPLIED','REJECTED'))
);
CREATE INDEX idx_inbound_tracking_received ON inbound_tracking_event(received_at,id);
CREATE INDEX idx_inbound_tracking_state ON inbound_tracking_event(state,received_at);
CREATE INDEX idx_inbound_tracking_number ON inbound_tracking_event(tracking);
