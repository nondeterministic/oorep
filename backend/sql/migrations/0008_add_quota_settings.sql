-- Migration: 0008_add_quota_settings.sql
-- Purpose: System defaults and per-user overrides for file/case quotas.
-- Local-first: apply to local DB for development/testing; prod apply is a later final step (see README.md).

BEGIN;

CREATE TABLE IF NOT EXISTS meta.system_settings (
    id boolean PRIMARY KEY DEFAULT true CHECK (id = true),
    max_files_per_user integer NOT NULL DEFAULT 20 CHECK (max_files_per_user > 0),
    max_cases_per_file integer NOT NULL DEFAULT 20 CHECK (max_cases_per_file > 0),
    updated_at timestamptz NOT NULL DEFAULT now()
);

INSERT INTO meta.system_settings (id, max_files_per_user, max_cases_per_file)
VALUES (true, 20, 20)
ON CONFLICT (id) DO NOTHING;

ALTER TABLE public.member ADD COLUMN IF NOT EXISTS max_files_override integer;
ALTER TABLE public.member ADD COLUMN IF NOT EXISTS max_cases_per_file_override integer;

COMMIT;
