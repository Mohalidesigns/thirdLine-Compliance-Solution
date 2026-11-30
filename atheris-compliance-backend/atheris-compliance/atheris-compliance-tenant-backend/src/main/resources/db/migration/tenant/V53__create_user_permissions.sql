CREATE TABLE IF NOT EXISTS user_permissions (
    user_permission_id SERIAL PRIMARY KEY,
    user_id            INT NOT NULL REFERENCES users(user_id),
    resource           VARCHAR(50) NOT NULL,
    access_level       VARCHAR(10) NOT NULL,
    created_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    updated_at         TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
    CONSTRAINT uq_user_permission UNIQUE (user_id, resource)
);

CREATE INDEX idx_user_permissions_user ON user_permissions(user_id);
