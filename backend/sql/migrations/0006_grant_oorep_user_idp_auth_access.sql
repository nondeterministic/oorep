-- Migration: 0006_grant_oorep_user_idp_auth_access.sql
-- Purpose: Grant least-privilege auth lookup access to oorep_user_idp (for IDP cutover).
-- Local-first / prod-later: apply manually as DB admin/superuser.
-- Notes:
--   - Required for the switched IDP query (join public.member + auth.credentials).
--   - Least privilege only: no hash access beyond auth.credentials(member_id,hash).
--   - Safe to run before switching IDP config; keep old member.hash grants until verified.

BEGIN;

DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'oorep_user_idp') THEN
    EXECUTE 'GRANT USAGE ON SCHEMA auth TO oorep_user_idp';
    EXECUTE 'GRANT SELECT (member_id, hash) ON TABLE auth.credentials TO oorep_user_idp';
    EXECUTE 'GRANT SELECT (member_id, member_name) ON TABLE public.member TO oorep_user_idp';
  ELSE
    RAISE NOTICE 'Role oorep_user_idp does not exist; skipping grants.';
  END IF;
END $$;

COMMIT;
