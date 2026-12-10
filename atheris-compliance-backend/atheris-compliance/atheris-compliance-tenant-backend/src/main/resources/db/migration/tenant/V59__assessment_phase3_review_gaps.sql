ALTER TABLE assessment_instances ADD COLUMN IF NOT EXISTS reviewed_by_name TEXT;
ALTER TABLE assessment_templates ADD COLUMN IF NOT EXISTS adopted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE assessment_adoption_requests ADD COLUMN IF NOT EXISTS submitted_adopted_template_id BIGINT REFERENCES assessment_templates(template_id);
UPDATE assessment_templates SET adopted = TRUE WHERE source = 'ADOPTED';
ALTER TABLE assessment_responses ADD COLUMN IF NOT EXISTS gap_converted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE assessment_responses ADD COLUMN IF NOT EXISTS finding_id BIGINT;
CREATE TABLE IF NOT EXISTS assessment_attestations (
    attestation_id BIGSERIAL PRIMARY KEY,
    instance_id BIGINT NOT NULL REFERENCES assessment_instances(instance_id) ON DELETE CASCADE,
    assessment_version INTEGER NOT NULL DEFAULT 1,
    attested_by_user_id INT,
    attested_by_name TEXT,
    role_designation TEXT,
    statement TEXT NOT NULL,
    statement_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(40) NOT NULL DEFAULT 'CONFIRMED',
    confirmed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_assessment_attestations_instance ON assessment_attestations(instance_id, confirmed_at DESC);
ALTER TABLE assessment_approvals ADD COLUMN IF NOT EXISTS related_entity_id BIGINT;
CREATE TABLE IF NOT EXISTS assessment_response_history (
    history_id BIGSERIAL PRIMARY KEY,
    response_id BIGINT NOT NULL REFERENCES assessment_responses(response_id) ON DELETE CASCADE,
    response_value TEXT,
    comment TEXT,
    not_applicable BOOLEAN NOT NULL DEFAULT FALSE,
    na_justification TEXT,
    changed_by_user_id INT,
    changed_by_name TEXT,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_assessment_response_history_response ON assessment_response_history(response_id, changed_at DESC);
ALTER TABLE assessment_response_history ADD COLUMN IF NOT EXISTS reviewer_comment TEXT;
ALTER TABLE assessment_response_history ADD COLUMN IF NOT EXISTS validation_status VARCHAR(40);
