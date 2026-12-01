CREATE TABLE calendar_feed_tokens (
    user_id uuid PRIMARY KEY REFERENCES users(id),
    token_hash varchar(64) NOT NULL UNIQUE
);
