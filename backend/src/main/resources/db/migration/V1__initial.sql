CREATE TABLE party (
 id UUID PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 kind VARCHAR(20) NOT NULL, name VARCHAR(120) NOT NULL,
 email VARCHAR(180) NOT NULL, country VARCHAR(2) NOT NULL,
 active BOOLEAN NOT NULL DEFAULT TRUE, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE vehicle (
 id UUID PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 plate VARCHAR(20) NOT NULL UNIQUE, model VARCHAR(100) NOT NULL,
 capacity_kg NUMERIC(14,2) NOT NULL CHECK(capacity_kg > 0),
 carrier_id UUID NOT NULL REFERENCES party(id), active BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE shipment (
 id UUID PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0, event_sequence BIGINT NOT NULL DEFAULT 0,
 tracking VARCHAR(40) NOT NULL UNIQUE, description VARCHAR(240) NOT NULL,
 customer_id UUID NOT NULL REFERENCES party(id), carrier_id UUID NOT NULL REFERENCES party(id),
 driver_id UUID REFERENCES party(id), vehicle_id UUID REFERENCES vehicle(id),
 origin VARCHAR(120) NOT NULL, origin_country VARCHAR(2) NOT NULL,
 destination VARCHAR(120) NOT NULL, destination_country VARCHAR(2) NOT NULL,
 transport_mode VARCHAR(20) NOT NULL, status VARCHAR(30) NOT NULL,
 priority VARCHAR(20) NOT NULL, eta TIMESTAMP WITH TIME ZONE NOT NULL,
 delivered_at TIMESTAMP WITH TIME ZONE, weight_kg NUMERIC(14,2) NOT NULL CHECK(weight_kg > 0),
 freight_amount NUMERIC(14,2) NOT NULL CHECK(freight_amount >= 0), currency VARCHAR(3) NOT NULL,
 created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_shipment_status_eta ON shipment(status,eta);
CREATE INDEX idx_shipment_customer ON shipment(customer_id);
CREATE TABLE tracking_event (
 id UUID PRIMARY KEY, shipment_id UUID NOT NULL REFERENCES shipment(id),
 status VARCHAR(30) NOT NULL, location VARCHAR(160) NOT NULL,
 note VARCHAR(1000) NOT NULL, actor VARCHAR(80) NOT NULL, occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX idx_event_shipment_time ON tracking_event(shipment_id,occurred_at);
CREATE TABLE incident (
 id UUID PRIMARY KEY, version BIGINT NOT NULL DEFAULT 0,
 shipment_id UUID NOT NULL REFERENCES shipment(id), title VARCHAR(160) NOT NULL,
 description VARCHAR(2000) NOT NULL, severity VARCHAR(20) NOT NULL,
 status VARCHAR(25) NOT NULL, resolution VARCHAR(2000),
 created_at TIMESTAMP WITH TIME ZONE NOT NULL, resolved_at TIMESTAMP WITH TIME ZONE
);
CREATE INDEX idx_incident_status ON incident(status,severity);
CREATE TABLE audit_entry (
 id UUID PRIMARY KEY, actor VARCHAR(80) NOT NULL, action VARCHAR(80) NOT NULL,
 entity_id VARCHAR(80) NOT NULL, detail VARCHAR(2000) NOT NULL,
 occurred_at TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE TABLE agent_run (
 id UUID PRIMARY KEY, actor VARCHAR(80) NOT NULL, question VARCHAR(2000) NOT NULL,
 provider VARCHAR(40) NOT NULL, answer TEXT NOT NULL,
 tools TEXT NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL
);
