-- Migration: 0012_add_member_entitlements.sql
-- Purpose: Add a generic, additive entitlement/subscription ledger for future membership billing/onboarding.
-- Local-first: apply to local DB for development/testing; prod apply is a later final step.
-- Note: intentionally generic (no provider-specific coupling). Current app code does not depend on this table.

BEGIN;

CREATE TABLE IF NOT EXISTS meta.member_entitlements (
    id BIGSERIAL PRIMARY KEY,
    member_id INTEGER NOT NULL REFERENCES public.member(member_id) ON DELETE CASCADE,
    kind TEXT NOT NULL,
    status TEXT NOT NULL,
    valid_from TIMESTAMPTZ NULL,
    valid_until TIMESTAMPTZ NULL,
    source TEXT NOT NULL DEFAULT 'manual',
    external_ref TEXT NULL,
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    notes TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_member_entitlements_member_id
    ON meta.member_entitlements(member_id);

CREATE INDEX IF NOT EXISTS idx_member_entitlements_member_kind_status
    ON meta.member_entitlements(member_id, kind, status);

CREATE INDEX IF NOT EXISTS idx_member_entitlements_external_ref
    ON meta.member_entitlements(external_ref)
    WHERE external_ref IS NOT NULL;

COMMIT;
