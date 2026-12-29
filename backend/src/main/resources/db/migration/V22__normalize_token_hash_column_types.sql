ALTER TABLE refresh_tokens
    ALTER COLUMN token_hash TYPE VARCHAR(64),
    ALTER COLUMN replaced_by_hash TYPE VARCHAR(64);

ALTER TABLE account_action_tokens
    ALTER COLUMN token_hash TYPE VARCHAR(64);

ALTER TABLE comparison_share_links
    ALTER COLUMN token_hash TYPE VARCHAR(64);
