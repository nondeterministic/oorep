-- Migration: 0001_create_meta_schema.sql
-- Purpose: Add meta schema for legal/policy metadata (terms/privacy/data protection, etc.)
-- Local-first: apply to local DB for development/testing; prod apply is a later final step (see README.md).
-- Notes:
--   - No Play evolutions. Apply once in order with psql.
--   - Stores actual text in content_text (free text). A single canonical URL may point to the latest
--     published version externally, but historical versions are tracked here.
--   - member_acceptances references public.member(member_id); FK type must match existing column.

BEGIN;

CREATE SCHEMA IF NOT EXISTS meta;

-- Versioned documents (one row per published version per document type)
CREATE TABLE IF NOT EXISTS meta.terms_versions (
    id           BIGSERIAL PRIMARY KEY,
    doc_type     VARCHAR(64) NOT NULL,
    version      VARCHAR(64) NOT NULL,
    title        TEXT NOT NULL,
    content_text TEXT NOT NULL,
    content_url  TEXT,
    published_at TIMESTAMPTZ NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT meta_terms_versions_doc_type_version_unique UNIQUE (doc_type, version)
);

CREATE INDEX IF NOT EXISTS meta_terms_versions_doc_type_idx
    ON meta.terms_versions (doc_type);

CREATE INDEX IF NOT EXISTS meta_terms_versions_published_at_idx
    ON meta.terms_versions (published_at);

-- Auditable acceptance records: who accepted which version, when (plus optional request context)
CREATE TABLE IF NOT EXISTS meta.member_acceptances (
    id               BIGSERIAL PRIMARY KEY,
    member_id        INTEGER NOT NULL REFERENCES public.member(member_id) ON DELETE RESTRICT,
    doc_type         VARCHAR(64) NOT NULL,
    terms_version_id BIGINT NOT NULL REFERENCES meta.terms_versions(id) ON DELETE RESTRICT,
    accepted_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    ip_address       INET,
    user_agent       TEXT
);

CREATE INDEX IF NOT EXISTS meta_member_acceptances_member_id_idx
    ON meta.member_acceptances (member_id);

CREATE INDEX IF NOT EXISTS meta_member_acceptances_terms_version_id_idx
    ON meta.member_acceptances (terms_version_id);

CREATE INDEX IF NOT EXISTS meta_member_acceptances_member_doc_time_idx
    ON meta.member_acceptances (member_id, doc_type, accepted_at DESC);

-- Grants: adjust to your local/app roles as needed (least privilege). Examples (commented):
-- GRANT USAGE ON SCHEMA meta TO oorep_user;
-- GRANT SELECT, INSERT ON meta.terms_versions TO oorep_user;
-- GRANT SELECT, INSERT ON meta.member_acceptances TO oorep_user;
-- GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA meta TO oorep_user;

COMMIT;
