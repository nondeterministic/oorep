-- Migration: 0005_auth_idp_grants_and_cutover_notes.sql
-- Purpose: Prepare least-privilege grants and IDP cutover for auth schema (step 3/5 prep).
-- Local-first / prod-later: review and apply manually per environment. DO NOT drop public.member.hash yet.
--
-- Context (current IDP query, external SimpleSAMLphp config):
--   SELECT * FROM (
--     SELECT member_id as userid, member_name, (hash = crypt(:password, hash)) AS pswmatch
--     FROM member
--     WHERE member_name = :username
--   ) as results WHERE pswmatch = TRUE;
--
-- Target IDP query after cutover (requires grants below):
--   (Credential check only; ban/expiry are enforced by the app.)
--   SELECT * FROM (
--     SELECT m.member_id AS userid, m.member_name, (c.hash = crypt(:password, c.hash)) AS pswmatch
--     FROM public.member m
--     JOIN auth.credentials c ON c.member_id = m.member_id
--     WHERE m.member_name = :username
--   ) AS results WHERE pswmatch = TRUE;
--
-- IMPORTANT: keep oorep_user_idp least-privilege. Do not grant oorep_user access to hashes.

BEGIN;

-- Minimal grants for IDP role (adjust role name if different).
-- GRANT USAGE ON SCHEMA auth TO oorep_user_idp;
-- GRANT SELECT (member_id, hash) ON TABLE auth.credentials TO oorep_user_idp;
-- GRANT SELECT (member_id, member_name) ON TABLE public.member TO oorep_user_idp;
--
-- After IDP config is switched and verified:
-- REVOKE SELECT (hash) ON TABLE public.member FROM oorep_user_idp;  -- if previously granted
-- -- Later, after verification/backups:
-- -- ALTER TABLE public.member DROP COLUMN hash;

COMMIT;
