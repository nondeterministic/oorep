-- Migration: 0003_backfill_member_acceptances.sql
-- Purpose: Backfill acceptances so every existing member has an acceptance row for every current terms version.
-- Local-first: apply to local DB for development/testing; prod apply is a later final step (see README.md).
-- Notes:
--   - Idempotent-ish: inserts only missing (member_id, terms_version_id) pairs.
--   - Review before applying to production (accepted_at will be "now()" at apply time; adjust if you need a historical date).

BEGIN;

INSERT INTO meta.member_acceptances (member_id, doc_type, terms_version_id, accepted_at, user_agent)
SELECT m.member_id, tv.doc_type, tv.id, now(), 'migration-backfill'
FROM public.member m
CROSS JOIN meta.terms_versions tv
WHERE NOT EXISTS (
  SELECT 1 FROM meta.member_acceptances ma
  WHERE ma.member_id = m.member_id AND ma.terms_version_id = tv.id
);

COMMIT;
