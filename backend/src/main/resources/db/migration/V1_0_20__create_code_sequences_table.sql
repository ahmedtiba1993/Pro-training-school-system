CREATE SEQUENCE IF NOT EXISTS code_sequence_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS code_sequences (
    id BIGINT PRIMARY KEY DEFAULT nextval('code_sequence_seq'),
    scope_key VARCHAR(64) NOT NULL,
    last_value BIGINT NOT NULL,
    created_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    modified_date TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_code_sequences_scope_key UNIQUE (scope_key)
);
