ALTER TABLE users ADD COLUMN follow_up_days integer NOT NULL DEFAULT 7 CHECK (follow_up_days >= 0);
ALTER TABLE reminders DROP CONSTRAINT reminders_status_check;
ALTER TABLE reminders ADD CONSTRAINT reminders_status_check CHECK (status IN ('PENDING','SENT','DONE','CANCELLED'));
CREATE TABLE digest_deliveries (user_id uuid NOT NULL REFERENCES users(id), digest_date date NOT NULL, PRIMARY KEY (user_id, digest_date));
