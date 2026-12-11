-- Migration: 0004_create_auth_schema.sql
-- Purpose: Additive auth schema for credentials (step 3 of DB separation plan).
-- Local-first: apply to local DB for development/testing; prod apply is a later final step (see README.md).
-- Notes:
--   - DOES NOT remove or change public.member.hash (IDP currently reads it; keep compatibility).
--   - Copies existing hashes into auth.credentials. Application should dual-write during transition.
--   - Grants for oorep_user_idp are commented; apply/adjust as appropriate per environment.

BEGIN;

CREATE SCHEMA IF NOT EXISTS auth;

CREATE TABLE IF NOT EXISTS auth.credentials (
    member_id  INTEGER PRIMARY KEY REFERENCES public.member(member_id) ON DELETE CASCADE,
    hash       TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Copy existing password hashes (only where present)
INSERT INTO auth.credentials (member_id, hash, created_at, updated_at)
SELECT member_id, hash, now(), now()
FROM public.member
WHERE hash IS NOT NULL AND hash <> ''
ON CONFLICT (member_id) DO UPDATE SET
  hash = EXCLUDED.hash,
  updated_at = now();

-- Grants (adjust role names to your environment; least privilege)
-- GRANT USAGE ON SCHEMA auth TO oorep_user_idp;
-- GRANT SELECT (member_id, hash) ON auth.credentials TO oorep_user_idp;
-- The IDP currently queries public.member(member_id, member_name, hash) directly.
-- Keep existing public.member grants until IDP config is switched and verified.

COMMIT;
