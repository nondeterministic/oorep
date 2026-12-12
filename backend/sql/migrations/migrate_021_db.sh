#!/usr/bin/env bash
set -euo pipefail

# Step 2/5 (DB migration) for OOREP 0.21
# Runs additive migrations in order. Stops on first error.
#
# Usage (recommended on prod): run as root, after backup, on a PROD-BACKUP CLONE first.
#   sudo DB_NAME=oorep DB_ADMIN_USER=postgres bash backend/sql/migrations/migrate_021_db.sh
#
# Config (env vars):
#   DB_NAME       (default: oorep)
#   DB_HOST       (default: empty -> local socket)
#   DB_PORT       (default: empty -> psql default)
#   DB_ADMIN_USER (default: postgres)
#   PGPASSWORD    (optional; if needed)

DB_NAME="${DB_NAME:-oorep}"
DB_ADMIN_USER="${DB_ADMIN_USER:-postgres}"
DB_HOST="${DB_HOST:-}"
DB_PORT="${DB_PORT:-}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

PSQL=(psql -v ON_ERROR_STOP=1 -U "$DB_ADMIN_USER" -d "$DB_NAME")
if [[ -n "$DB_HOST" ]]; then PSQL+=( -h "$DB_HOST" ); fi
if [[ -n "$DB_PORT" ]]; then PSQL+=( -p "$DB_PORT" ); fi

MIGRATIONS=(
  "0001_create_meta_schema.sql"
  "0002_seed_terms_versions.sql"
  "0003_backfill_member_acceptances.sql"
  "0004_create_auth_schema.sql"
  "0006_grant_oorep_user_idp_auth_access.sql"
  "0008_add_quota_settings.sql"
  "0009_add_audit_log.sql"
  "0011_add_system_banner.sql"
  "0012_add_member_entitlements.sql"
)

echo "== OOREP 0.21 DB migration =="
echo "DB: name=$DB_NAME user=$DB_ADMIN_USER host=${DB_HOST:-<local-socket>} port=${DB_PORT:-<default>}"
echo "Migrations dir: $SCRIPT_DIR"
echo
echo "IMPORTANT: run this on a prod-backup clone first. Ensure you have a fresh backup before prod."
echo

for m in "${MIGRATIONS[@]}"; do
  f="$SCRIPT_DIR/$m"
  if [[ ! -f "$f" ]]; then
    echo "ERROR: missing migration file: $f" >&2
    exit 1
  fi
  echo ">> Applying $m"
  "${PSQL[@]}" -f "$f"
  echo "OK: $m"
  echo
done

echo "== Done. =="
echo "Next manual steps:"
echo "  1) Switch SimpleSAMLphp IDP query (see ROLLOUT-0.21-auth-meta.md)"
echo "  2) Test login"
echo "  3) Deploy matching app"
echo "  4) Run finalize_021_drop_hash.sh ONLY after login/app verification"
