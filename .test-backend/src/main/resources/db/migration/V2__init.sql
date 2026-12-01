CREATE TABLE users (
 id uuid PRIMARY KEY, email varchar(255) NOT NULL UNIQUE, password_hash varchar(255) NOT NULL,
 display_name varchar(255) NOT NULL, created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE refresh_tokens (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), token_hash varchar(255) NOT NULL UNIQUE,
 expires_at timestamptz NOT NULL, revoked_at timestamptz
);
CREATE TABLE companies (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), name varchar(255) NOT NULL,
 website varchar(2048), notes text, UNIQUE (id, user_id)
);
CREATE UNIQUE INDEX companies_user_lower_name_uk ON companies (user_id, lower(name));
CREATE TABLE job_applications (
 id uuid PRIMARY KEY, user_id uuid NOT NULL REFERENCES users(id), company_id uuid NOT NULL,
 title varchar(255) NOT NULL, job_url varchar(2048), location varchar(255),
 salary_min numeric(19,2), salary_max numeric(19,2), currency varchar(3),
 status varchar(20) NOT NULL CHECK (status IN ('APPLIED','INTERVIEW','OFFER','REJECTED')),
 position integer NOT NULL CHECK (position >= 0), applied_at timestamptz, notes text,
 created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(),
 version bigint NOT NULL DEFAULT 0, UNIQUE (id, user_id),
 FOREIGN KEY (company_id, user_id) REFERENCES companies(id, user_id),
 CHECK (salary_min IS NULL OR salary_max IS NULL OR salary_min <= salary_max)
);
CREATE INDEX job_applications_user_status_position_idx ON job_applications(user_id, status, position);
CREATE TABLE status_history (
 id uuid PRIMARY KEY, application_id uuid NOT NULL REFERENCES job_applications(id),
 from_status varchar(20) CHECK (from_status IN ('APPLIED','INTERVIEW','OFFER','REJECTED')),
 to_status varchar(20) NOT NULL CHECK (to_status IN ('APPLIED','INTERVIEW','OFFER','REJECTED')),
 changed_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE contacts (
 id uuid PRIMARY KEY, application_id uuid NOT NULL REFERENCES job_applications(id),
 name varchar(255) NOT NULL, email varchar(255), role varchar(255)
);
CREATE TABLE reminders (
 id uuid PRIMARY KEY, application_id uuid NOT NULL, user_id uuid NOT NULL REFERENCES users(id),
 due_at timestamptz NOT NULL, message text NOT NULL,
 type varchar(20) NOT NULL CHECK (type IN ('FOLLOW_UP','INTERVIEW','CUSTOM')),
 status varchar(20) NOT NULL CHECK (status IN ('PENDING','SENT','DONE')), sent_at timestamptz,
 FOREIGN KEY (application_id, user_id) REFERENCES job_applications(id, user_id)
);
CREATE INDEX reminders_status_due_at_idx ON reminders(status, due_at);
CREATE INDEX refresh_tokens_user_idx ON refresh_tokens(user_id);
CREATE INDEX status_history_application_idx ON status_history(application_id);
CREATE INDEX contacts_application_idx ON contacts(application_id);
CREATE INDEX reminders_application_idx ON reminders(application_id);
