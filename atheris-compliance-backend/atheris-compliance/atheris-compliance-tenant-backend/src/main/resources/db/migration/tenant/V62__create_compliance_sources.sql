-- Compliance Sources: the umbrella register for Regulations, Standards, Internal Policies and Processes.
-- A source may carry obligations (regulation-style) and/or link directly to controls.
CREATE TABLE IF NOT EXISTS compliance_sources (
    source_id      BIGSERIAL PRIMARY KEY,
    kind           VARCHAR(30) NOT NULL,
    code           VARCHAR(64),
    name           TEXT NOT NULL,
    description    TEXT,
    theme          VARCHAR(120),
    issuer         TEXT,
    jurisdiction   VARCHAR(120),
    version_label  VARCHAR(120),
    source_url     TEXT,
    regulation_id  BIGINT,
    is_internal    BOOLEAN NOT NULL DEFAULT FALSE,
    status         VARCHAR(30) NOT NULL DEFAULT 'Active',
    created_by_user_id INT,
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE UNIQUE INDEX idx_compliance_sources_code ON compliance_sources(code) WHERE code IS NOT NULL;
CREATE INDEX idx_compliance_sources_kind ON compliance_sources(kind);
CREATE INDEX idx_compliance_sources_regulation ON compliance_sources(regulation_id);

CREATE TABLE IF NOT EXISTS source_controls (
    id          BIGSERIAL PRIMARY KEY,
    source_id   BIGINT NOT NULL REFERENCES compliance_sources(source_id) ON DELETE CASCADE,
    control_id  INT NOT NULL REFERENCES controls(control_id) ON DELETE CASCADE,
    created_at  TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE UNIQUE INDEX idx_source_controls_pair ON source_controls(source_id, control_id);
CREATE INDEX idx_source_controls_source ON source_controls(source_id);
CREATE INDEX idx_source_controls_control ON source_controls(control_id);
