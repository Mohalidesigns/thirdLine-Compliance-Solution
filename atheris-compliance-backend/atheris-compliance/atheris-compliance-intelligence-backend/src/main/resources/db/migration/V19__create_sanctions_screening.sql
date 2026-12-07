-- Sanctions screening: provider-managed, versioned sanctions lists (OpenSanctions is the first provider).
-- Intel fetches external list data, normalizes it into entries, tracks versions/snapshots, and
-- exposes it to tenants for local storage + search.

CREATE TABLE IF NOT EXISTS sanctions_provider (
    provider_id    BIGSERIAL PRIMARY KEY,
    code           VARCHAR(64) NOT NULL UNIQUE,
    name           VARCHAR(255) NOT NULL,
    base_url       VARCHAR(500),
    enabled        BOOLEAN NOT NULL DEFAULT TRUE,
    config         JSONB,
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS sanctions_dataset (
    dataset_id     BIGSERIAL PRIMARY KEY,
    provider_id    BIGINT NOT NULL REFERENCES sanctions_provider(provider_id) ON DELETE CASCADE,
    code           VARCHAR(128) NOT NULL UNIQUE,
    label          VARCHAR(255) NOT NULL,
    country        VARCHAR(64),
    authority      VARCHAR(255),
    source_url     VARCHAR(1000),
    enabled        BOOLEAN NOT NULL DEFAULT TRUE,
    refresh_minutes INT NOT NULL DEFAULT 360,
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_sanctions_dataset_provider ON sanctions_dataset(provider_id);

CREATE TABLE IF NOT EXISTS sanctions_snapshot (
    snapshot_id    BIGSERIAL PRIMARY KEY,
    dataset_id     BIGINT NOT NULL REFERENCES sanctions_dataset(dataset_id) ON DELETE CASCADE,
    version        VARCHAR(64) NOT NULL,
    checksum       VARCHAR(128),
    entity_count   INT,
    kind           VARCHAR(16) NOT NULL DEFAULT 'FULL',
    published_at   TIMESTAMP WITH TIME ZONE,
    fetched_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    status         VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    UNIQUE (dataset_id, version)
);

CREATE INDEX idx_sanctions_snapshot_dataset ON sanctions_snapshot(dataset_id, fetched_at DESC);

CREATE TABLE IF NOT EXISTS sanctions_list_entry (
    entry_id       BIGSERIAL PRIMARY KEY,
    dataset_id     BIGINT NOT NULL REFERENCES sanctions_dataset(dataset_id) ON DELETE CASCADE,
    external_id    VARCHAR(255) NOT NULL,
    schema_type    VARCHAR(64),
    caption        VARCHAR(500),
    name           TEXT,
    first_name     VARCHAR(255),
    middle_name    VARCHAR(255),
    last_name      VARCHAR(255),
    position       VARCHAR(255),
    title          VARCHAR(255),
    registration_number VARCHAR(255),
    incorporation_date  TIMESTAMP WITH TIME ZONE,
    aliases        JSONB,
    countries      JSONB,
    nationality    JSONB,
    birth_dates    JSONB,
    birth_places   JSONB,
    addresses      JSONB,
    phone_numbers  JSONB,
    identifiers    JSONB,
    topics         JSONB,
    programs       JSONB,
    reason         TEXT,
    comments       TEXT,
    press_release  TEXT,
    narrative_summary TEXT,
    birth_country  VARCHAR(255),
    birth_city     VARCHAR(255),
    sanction_date  TIMESTAMP WITH TIME ZONE,
    reference_no   VARCHAR(64),
    listing_date   TIMESTAMP WITH TIME ZONE,
    authority      VARCHAR(255),
    source_url     VARCHAR(1000),
    last_change    TIMESTAMP WITH TIME ZONE,
    raw            JSONB,
    dataset_version VARCHAR(64),
    search_text    TEXT,
    updated_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    UNIQUE (dataset_id, external_id)
);

CREATE INDEX idx_sanctions_entry_dataset ON sanctions_list_entry(dataset_id);
CREATE INDEX idx_sanctions_entry_external ON sanctions_list_entry(external_id);
CREATE INDEX idx_sanctions_entry_search ON sanctions_list_entry(lower(search_text));

CREATE TABLE IF NOT EXISTS sanctions_entry_delta (
    delta_id       BIGSERIAL PRIMARY KEY,
    dataset_id     BIGINT NOT NULL REFERENCES sanctions_dataset(dataset_id) ON DELETE CASCADE,
    version        VARCHAR(64) NOT NULL,
    op             VARCHAR(8) NOT NULL,
    external_id    VARCHAR(255) NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_sanctions_delta_dataset_version ON sanctions_entry_delta(dataset_id, version);
