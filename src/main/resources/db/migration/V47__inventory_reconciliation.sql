CREATE TABLE inventory.reconciliation_run (
    id UUID CONSTRAINT pk_reconciliation_run PRIMARY KEY,
    site_type VARCHAR(16) NOT NULL,
    site_id UUID NOT NULL,
    requested_by UUID,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT clock_timestamp(),
    completed_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(16) NOT NULL,
    issue_count INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT chk_run_site CHECK(site_type IN ('STORE','WAREHOUSE')),
    CONSTRAINT chk_run_status CHECK(status IN ('RUNNING','COMPLETED','FAILED') AND issue_count>=0)
);
CREATE INDEX idx_run_site ON inventory.reconciliation_run(site_type,site_id,started_at DESC);

CREATE TABLE inventory.reconciliation_issue (
    id UUID CONSTRAINT pk_reconciliation_issue PRIMARY KEY,
    site_type VARCHAR(16) NOT NULL,
    site_id UUID NOT NULL,
    category VARCHAR(48) NOT NULL,
    resource_id UUID NOT NULL,
    severity VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    opened_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT clock_timestamp(),
    resolved_at TIMESTAMP WITH TIME ZONE,
    resolved_by UUID,
    resolution VARCHAR(500),
    CONSTRAINT chk_issue_state CHECK(status IN ('OPEN','RESOLVED') AND (status='RESOLVED')=(resolved_at IS NOT NULL)),
    CONSTRAINT chk_issue_severity CHECK(severity IN ('WARNING','ERROR'))
);
CREATE UNIQUE INDEX uq_open_inventory_issue ON inventory.reconciliation_issue(site_type,site_id,category,resource_id)
    WHERE status='OPEN';

CREATE TABLE inventory.reconciliation_history (
    id UUID CONSTRAINT pk_reconciliation_history PRIMARY KEY,
    issue_id UUID NOT NULL CONSTRAINT fk_observation_issue REFERENCES inventory.reconciliation_issue(id),
    run_id UUID NOT NULL CONSTRAINT fk_observation_run REFERENCES inventory.reconciliation_run(id),
    action VARCHAR(16) NOT NULL,
    expected_value NUMERIC,
    actual_value NUMERIC,
    actor UUID,
    reason VARCHAR(500),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT clock_timestamp(),
    CONSTRAINT chk_observation_action CHECK(action IN ('DETECTED','RECHECKED','RESOLVED','RECOVERY'))
);
CREATE INDEX idx_observation_run ON inventory.reconciliation_history(run_id,issue_id);
CREATE INDEX idx_observation_issue ON inventory.reconciliation_history(issue_id,occurred_at DESC);
