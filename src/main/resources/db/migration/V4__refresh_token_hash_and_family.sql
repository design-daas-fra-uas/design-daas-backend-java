-- Refresh tokens are stored as SHA-256 (hex), never as the token itself, and every token belongs to
-- a family (one login). Presenting an already rotated token again revokes the whole family.

ALTER TABLE refresh_tokens RENAME COLUMN token_value TO token_hash;
ALTER TABLE refresh_tokens ALTER COLUMN token_hash TYPE VARCHAR(64);
ALTER TABLE refresh_tokens ADD COLUMN family_id VARCHAR(36);

-- Existing tokens: hash them in place (the clients keep their tokens) and give each its own family.
-- The hash is computed from the stored 64-character token, as the application does it.
UPDATE refresh_tokens
SET token_hash = encode(sha256(convert_to(token_hash, 'UTF8')), 'hex'),
    family_id  = gen_random_uuid()::text;

ALTER TABLE refresh_tokens ALTER COLUMN family_id SET NOT NULL;
CREATE INDEX idx_refresh_tokens_family_id ON refresh_tokens (family_id);
