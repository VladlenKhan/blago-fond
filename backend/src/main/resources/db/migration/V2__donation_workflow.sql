CREATE EXTENSION IF NOT EXISTS pg_trgm;

ALTER TABLE donors ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN uuid UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE;
CREATE UNIQUE INDEX donors_email_normalized ON donors (lower(email));

ALTER TABLE donations
    ADD COLUMN uuid UUID NOT NULL DEFAULT gen_random_uuid() UNIQUE,
    ADD COLUMN code VARCHAR(40),
    ADD COLUMN recurring BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN archived BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN updated_at TIMESTAMP,
    ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

UPDATE donations SET code = 'DON-' || id, updated_at = created_at;
ALTER TABLE donations ALTER COLUMN code SET NOT NULL, ALTER COLUMN updated_at SET NOT NULL;
ALTER TABLE donations ADD CONSTRAINT donations_code_unique UNIQUE (code);
ALTER TABLE donations ALTER COLUMN code SET DEFAULT ('DON-' || gen_random_uuid());
ALTER TABLE donations ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE donations DROP CONSTRAINT donations_donor_id_fkey;
ALTER TABLE donations ADD CONSTRAINT donations_donor_id_fkey FOREIGN KEY (donor_id) REFERENCES donors(id);
CREATE INDEX donations_donor ON donations(donor_id);
CREATE INDEX donations_status ON donations(status);
CREATE INDEX donations_archive_created ON donations(archived, created_at);
CREATE INDEX donations_amount ON donations(amount);
CREATE INDEX donations_search ON donations USING gin (lower(purpose) gin_trgm_ops);
CREATE INDEX donors_search ON donors USING gin (lower(full_name) gin_trgm_ops);
CREATE INDEX donations_code_search ON donations USING gin (lower(code) gin_trgm_ops);

CREATE TABLE donation_tags (
    donation_uuid UUID NOT NULL REFERENCES donations(uuid) ON DELETE CASCADE,
    tag VARCHAR(32) NOT NULL,
    PRIMARY KEY (donation_uuid, tag)
);
CREATE INDEX donation_tags_name ON donation_tags(tag);
