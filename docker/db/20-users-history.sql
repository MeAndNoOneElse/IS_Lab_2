SET search_path TO s465029;

CREATE TABLE users (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    username VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(32) NOT NULL CHECK (role IN ('USER', 'ADMIN'))
);

CREATE TABLE import_history (
    id BIGINT PRIMARY KEY DEFAULT nextval('book_creature_seq'),
    user_id BIGINT NOT NULL REFERENCES users(id),
    status VARCHAR(32) NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
    imported_count INTEGER NOT NULL DEFAULT 0,
    filename VARCHAR(255) NOT NULL,
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_import_history_created ON import_history(created_at);
CREATE INDEX idx_import_history_user ON import_history(user_id);
