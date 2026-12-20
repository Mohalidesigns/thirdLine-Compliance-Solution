-- Compliance Assessments (Question Bank + Templates). Question themes mirror control_themes:
-- a tenant-managed vocabulary, seeded from the bundled toolkit themes.
CREATE TABLE IF NOT EXISTS assessment_question_themes (
    theme_id     SERIAL PRIMARY KEY,
    name         VARCHAR(255) NOT NULL UNIQUE,
    description  TEXT,
    is_active    BOOLEAN DEFAULT true,
    created_at   TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at   TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS assessment_questions (
    question_id             BIGSERIAL PRIMARY KEY,
    code                    VARCHAR(64),
    text                    TEXT NOT NULL,
    theme_id                INT REFERENCES assessment_question_themes(theme_id),
    response_type           VARCHAR(40) NOT NULL DEFAULT 'YES_NO_PARTIAL',
    options                 JSONB,
    criticality             VARCHAR(20) NOT NULL DEFAULT 'Standard',
    evidence_to_attach      TEXT,
    is_mandatory            BOOLEAN DEFAULT true,
    evidence_required       BOOLEAN DEFAULT false,
    comment_required        BOOLEAN DEFAULT false,
    weight                  INTEGER DEFAULT 1,
    linked_obligation_id    BIGINT,
    linked_control_id       INT,
    status                  VARCHAR(30) DEFAULT 'Active',
    version                 INTEGER DEFAULT 1,
    created_by_user_id      INT,
    created_at              TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at              TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_questions_theme ON assessment_questions(theme_id);
CREATE INDEX idx_assessment_questions_status ON assessment_questions(status);
CREATE INDEX idx_assessment_questions_obligation ON assessment_questions(linked_obligation_id);
CREATE INDEX idx_assessment_questions_control ON assessment_questions(linked_control_id);

CREATE TABLE IF NOT EXISTS assessment_templates (
    template_id      BIGSERIAL PRIMARY KEY,
    code             VARCHAR(64),
    name             TEXT NOT NULL,
    category         VARCHAR(120),
    framework        VARCHAR(200),
    applies_to       TEXT,
    version_note     TEXT,
    description      TEXT,
    version          INTEGER DEFAULT 1,
    approved_version INTEGER,
    owner_user_id    INT,
    owner_name       VARCHAR(255),
    scoring          JSONB,
    approvals        JSONB,
    created_by_user_id INT,
    created_at       TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at       TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_templates_category ON assessment_templates(category);

CREATE TABLE IF NOT EXISTS assessment_template_questions (
    id                   BIGSERIAL PRIMARY KEY,
    template_id          BIGINT NOT NULL REFERENCES assessment_templates(template_id) ON DELETE CASCADE,
    question_id          BIGINT NOT NULL REFERENCES assessment_questions(question_id),
    section              VARCHAR(200),
    ordinal              INTEGER NOT NULL DEFAULT 0,
    weight_override      INTEGER,
    mandatory_override   BOOLEAN,
    evidence_override    BOOLEAN
);

CREATE INDEX idx_assessment_template_questions_template ON assessment_template_questions(template_id, ordinal);
CREATE INDEX idx_assessment_template_questions_question ON assessment_template_questions(question_id);

CREATE TABLE IF NOT EXISTS assessment_template_obligations (
    id             BIGSERIAL PRIMARY KEY,
    template_id    BIGINT NOT NULL REFERENCES assessment_templates(template_id) ON DELETE CASCADE,
    obligation_id  BIGINT NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX idx_assessment_template_obligations_template ON assessment_template_obligations(template_id);
CREATE INDEX idx_assessment_template_obligations_obligation ON assessment_template_obligations(obligation_id);
