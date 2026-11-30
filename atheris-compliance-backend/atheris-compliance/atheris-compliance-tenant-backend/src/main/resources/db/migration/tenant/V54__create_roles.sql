CREATE TABLE IF NOT EXISTS roles (
    role_id        SERIAL PRIMARY KEY,
    code           VARCHAR(50) NOT NULL UNIQUE,
    name           VARCHAR(120) NOT NULL,
    description    VARCHAR(255),
    default_scope  VARCHAR(20) NOT NULL DEFAULT 'ORGANISATION',
    is_system      BOOLEAN NOT NULL DEFAULT false,
    is_active      BOOLEAN NOT NULL DEFAULT true,
    created_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at     TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS role_permissions (
    role_permission_id SERIAL PRIMARY KEY,
    role_id            INT NOT NULL REFERENCES roles(role_id),
    resource           VARCHAR(50) NOT NULL,
    access_level       VARCHAR(10) NOT NULL,
    CONSTRAINT uq_role_permission UNIQUE (role_id, resource)
);

CREATE INDEX idx_role_permissions_role ON role_permissions(role_id);
