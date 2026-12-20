-- Assessment campaigns, adoption/approval requests, instances, responses, attestations.
CREATE TABLE IF NOT EXISTS assessment_adoption_requests (
    request_id          BIGSERIAL PRIMARY KEY,
    template_id         BIGINT NOT NULL REFERENCES assessment_templates(template_id),
    template_version    INTEGER NOT NULL DEFAULT 1,
    adopted_template_id BIGINT REFERENCES assessment_templates(template_id),
    purpose             TEXT,
    configuration       JSONB,
    requested_by_user_id INT,
    requested_by_name   VARCHAR(255),
    status              VARCHAR(40) NOT NULL DEFAULT 'PENDING_CCO_APPROVAL',
    decision            VARCHAR(40),
    decision_notes      TEXT,
    decided_by_user_id  INT,
    decided_by_name     VARCHAR(255),
    decided_at          TIMESTAMP WITH TIME ZONE,
    cycle               INTEGER NOT NULL DEFAULT 1,
    created_at          TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_adoption_status ON assessment_adoption_requests(status);
CREATE INDEX idx_assessment_adoption_template ON assessment_adoption_requests(template_id);

CREATE TABLE IF NOT EXISTS assessment_campaigns (
    campaign_id         BIGSERIAL PRIMARY KEY,
    reference           VARCHAR(64),
    name                TEXT NOT NULL,
    description         TEXT,
    purpose             VARCHAR(200),
    assessment_type     VARCHAR(120),
    framework           VARCHAR(200),
    assessment_period    VARCHAR(120),
    template_id         BIGINT NOT NULL REFERENCES assessment_templates(template_id),
    template_version    INTEGER NOT NULL DEFAULT 1,
    scope               JSONB,
    respondents         JSONB,
    settings            JSONB,
    scoring             JSONB,
    planned_start_date  DATE,
    response_deadline   DATE,
    review_deadline     DATE,
    attestation_deadline DATE,
    status              VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    decision            VARCHAR(40),
    decision_notes      TEXT,
    decided_by_user_id  INT,
    decided_by_name     VARCHAR(255),
    decided_at          TIMESTAMP WITH TIME ZONE,
    launched_at         TIMESTAMP WITH TIME ZONE,
    created_by_user_id  INT,
    created_at          TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_campaigns_status ON assessment_campaigns(status);
CREATE INDEX idx_assessment_campaigns_template ON assessment_campaigns(template_id);

CREATE TABLE IF NOT EXISTS assessment_instances (
    instance_id        BIGSERIAL PRIMARY KEY,
    campaign_id        BIGINT NOT NULL REFERENCES assessment_campaigns(campaign_id) ON DELETE CASCADE,
    template_id        BIGINT NOT NULL REFERENCES assessment_templates(template_id),
    template_version   INTEGER NOT NULL DEFAULT 1,
    reference          VARCHAR(64),
    respondent_user_id INT,
    respondent_name    VARCHAR(255),
    department_id      INT,
    department_name    VARCHAR(255),
    team_id            INT,
    status             VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    score              NUMERIC(6,2),
    compliance_status  VARCHAR(40),
    completion_pct     NUMERIC(6,2),
    submitted_at       TIMESTAMP WITH TIME ZONE,
    submitted_by_name  VARCHAR(255),
    attested           BOOLEAN DEFAULT false,
    attested_by_name   VARCHAR(255),
    attestor_user_id   INT,
    attested_at        TIMESTAMP WITH TIME ZONE,
    attestation_statement VARCHAR(500),
    reviewed_at        TIMESTAMP WITH TIME ZONE,
    reviewed_by_user_id INT,
    review_decision    VARCHAR(40),
    review_notes       TEXT,
    closed_at          TIMESTAMP WITH TIME ZONE,
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_instances_campaign ON assessment_instances(campaign_id);
CREATE INDEX idx_assessment_instances_respondent ON assessment_instances(respondent_user_id);
CREATE INDEX idx_assessment_instances_status ON assessment_instances(status);

CREATE TABLE IF NOT EXISTS assessment_instance_obligations (
    id             BIGSERIAL PRIMARY KEY,
    instance_id    BIGINT NOT NULL REFERENCES assessment_instances(instance_id) ON DELETE CASCADE,
    obligation_id  BIGINT NOT NULL,
    rating         VARCHAR(40),
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_instance_obligations_instance ON assessment_instance_obligations(instance_id);
CREATE INDEX idx_assessment_instance_obligations_obligation ON assessment_instance_obligations(obligation_id);

CREATE TABLE IF NOT EXISTS assessment_responses (
    response_id        BIGSERIAL PRIMARY KEY,
    instance_id        BIGINT NOT NULL REFERENCES assessment_instances(instance_id) ON DELETE CASCADE,
    question_id        BIGINT NOT NULL REFERENCES assessment_questions(question_id),
    question_version   INTEGER NOT NULL DEFAULT 1,
    section            VARCHAR(200),
    ordinal            INTEGER NOT NULL DEFAULT 0,
    response_value     TEXT,
    comment            TEXT,
    not_applicable     BOOLEAN DEFAULT false,
    na_justification   TEXT,
    validation_status  VARCHAR(40) DEFAULT 'PENDING',
    reviewer_comment   TEXT,
    responded_by_user_id INT,
    responded_by_name  VARCHAR(255),
    responded_at       TIMESTAMP WITH TIME ZONE,
    updated_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_responses_instance ON assessment_responses(instance_id, ordinal);
CREATE INDEX idx_assessment_responses_question ON assessment_responses(question_id);

CREATE TABLE IF NOT EXISTS assessment_approvals (
    approval_id        BIGSERIAL PRIMARY KEY,
    subject_type       VARCHAR(30) NOT NULL,
    subject_id         BIGINT NOT NULL,
    stage              VARCHAR(60),
    version_reviewed   INTEGER,
    decision           VARCHAR(40),
    comments           TEXT,
    previous_state     VARCHAR(40),
    next_state         VARCHAR(40),
    decided_by_user_id INT,
    decided_by_name    VARCHAR(255),
    decided_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_approvals_subject ON assessment_approvals(subject_type, subject_id);
