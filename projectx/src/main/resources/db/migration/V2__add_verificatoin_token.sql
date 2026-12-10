CREATE TABLE verification_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_email_id BIGINT NOT NULL REFERENCES user_emails(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    used_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX idx_verification_token_hash ON verification_tokens(token_hash);