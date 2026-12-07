-- Local sanctions screening: the tenant keeps a local copy of the Intel-managed sanctions lists
-- (dataset version watermark + list entries) and screens its own monitored entities against them.

CREATE TABLE IF NOT EXISTS screening_dataset_state (
    state_id        BIGSERIAL PRIMARY KEY,
    dataset_code    VARCHAR(128) NOT NULL UNIQUE,
    label           VARCHAR(255),
    local_version   VARCHAR(64),
    entry_count     INT NOT NULL DEFAULT 0,
    last_synced_at  TIMESTAMP WITH TIME ZONE,
    created_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS screening_list_entry (
    entry_id        BIGSERIAL PRIMARY KEY,
    dataset_code    VARCHAR(128) NOT NULL,
    external_id     VARCHAR(255) NOT NULL,
    schema_type     VARCHAR(64),
    caption         VARCHAR(500),
    name            TEXT,
    first_name      VARCHAR(255),
    middle_name     VARCHAR(255),
    last_name       VARCHAR(255),
    position        VARCHAR(255),
    title           VARCHAR(255),
    registration_number VARCHAR(255),
    incorporation_date  TIMESTAMP WITH TIME ZONE,
    aliases         JSONB,
    countries       JSONB,
    nationality     JSONB,
    birth_dates     JSONB,
    birth_places    JSONB,
    addresses       JSONB,
    phone_numbers   JSONB,
    identifiers     JSONB,
    topics          JSONB,
    programs        JSONB,
    reason          TEXT,
    comments        TEXT,
    press_release   TEXT,
    narrative_summary TEXT,
    birth_country   VARCHAR(255),
    birth_city      VARCHAR(255),
    sanction_date   TIMESTAMP WITH TIME ZONE,
    reference_no    VARCHAR(64),
    listing_date    TIMESTAMP WITH TIME ZONE,
    authority       VARCHAR(255),
    source_url      VARCHAR(1000),
    dataset_version VARCHAR(64),
    search_text     TEXT,
    updated_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE (dataset_code, external_id)
);

CREATE INDEX idx_screening_entry_dataset ON screening_list_entry(dataset_code);
CREATE INDEX idx_screening_entry_search ON screening_list_entry(lower(search_text));

CREATE TABLE IF NOT EXISTS monitored_entity (
    entity_id          BIGSERIAL PRIMARY KEY,
    entity_type        VARCHAR(32) NOT NULL DEFAULT 'PERSON',
    name               VARCHAR(500) NOT NULL,
    aliases            JSONB,
    country            VARCHAR(64),
    birth_date         VARCHAR(32),
    registration_no    VARCHAR(128),
    stakeholder_id     INT,
    notes              TEXT,
    status             VARCHAR(32) NOT NULL DEFAULT 'MONITORED',
    last_screened_at   TIMESTAMP WITH TIME ZONE,
    created_by_user_id INT,
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_monitored_entity_status ON monitored_entity(status);

CREATE TABLE IF NOT EXISTS screening_match (
    match_id           BIGSERIAL PRIMARY KEY,
    monitored_entity_id BIGINT NOT NULL REFERENCES monitored_entity(entity_id) ON DELETE CASCADE,
    dataset_code       VARCHAR(128) NOT NULL,
    external_id        VARCHAR(255) NOT NULL,
    matched_name       VARCHAR(500),
    schema_type        VARCHAR(64),
    dataset_version    VARCHAR(64),
    matched_on         VARCHAR(64) NOT NULL DEFAULT 'NAME',
    disposition        VARCHAR(32) NOT NULL DEFAULT 'UNRESOLVED',
    reviewed_by_user_id INT,
    reviewed_at        TIMESTAMP WITH TIME ZONE,
    notes              TEXT,
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE (monitored_entity_id, dataset_code, external_id)
);

CREATE INDEX idx_screening_match_entity ON screening_match(monitored_entity_id);
CREATE INDEX idx_screening_match_disposition ON screening_match(disposition);
