-- Migration: 0007_drop_member_hash_column.sql
-- Purpose: Remove legacy password hash from public.member after auth.credentials cutover.
-- Local-first / prod-later: apply only when IDP uses auth.credentials query and matching app code is deployed.
-- Preconditions:
--   - 0004 applied (auth.credentials populated)
--   - App dual-writes removed / app writes auth.credentials only
--   - IDP config switched and verified
--   - Backup taken

BEGIN;

ALTER TABLE public.member DROP COLUMN IF EXISTS hash;

COMMIT;
