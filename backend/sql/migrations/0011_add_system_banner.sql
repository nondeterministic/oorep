-- Migration: 0011_add_system_banner.sql
-- Purpose: Add configurable system banner message (shown on top of app pages).
-- Local-first: apply to local DB for development/testing; prod apply is a later final step.

BEGIN;

ALTER TABLE meta.system_settings
    ADD COLUMN IF NOT EXISTS banner_text TEXT;

COMMIT;
