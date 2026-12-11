-- Migration: 0009_add_audit_log.sql
-- Purpose: Simple audit log for admin/user-sensitive actions.
-- Local-first: apply to local DB for development/testing; prod apply is a later final step (see README.md).

BEGIN;

CREATE TABLE IF NOT EXISTS meta.audit_log (
    id           BIGSERIAL PRIMARY KEY,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    actor_id     INTEGER,
    actor_name   VARCHAR(276),
    action       VARCHAR(128) NOT NULL,
    target_type  VARCHAR(64),
    target_id    VARCHAR(64),
    details      TEXT
);

CREATE INDEX IF NOT EXISTS meta_audit_log_created_at_idx ON meta.audit_log (created_at DESC);
CREATE INDEX IF NOT EXISTS meta_audit_log_action_idx ON meta.audit_log (action);
CREATE INDEX IF NOT EXISTS meta_audit_log_target_idx ON meta.audit_log (target_type, target_id);

COMMIT;
