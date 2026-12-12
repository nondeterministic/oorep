#!/usr/bin/env bash
set -euo pipefail

# Step 5/5 (finalize) for OOREP 0.21
# Drops legacy public.member.hash AFTER IDP+app have been verified on auth.credentials.
#
# Usage (recommended on prod): run as root ONLY after successful login/app verification.
#   sudo DB_NAME=oorep DB_ADMIN_USER=postgres bash backend/sql/migrations/finalize_021_drop_hash.sh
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
FILE="$SCRIPT_DIR/0007_drop_member_hash_column.sql"

PSQL=(psql -v ON_ERROR_STOP=1 -U "$DB_ADMIN_USER" -d "$DB_NAME")
if [[ -n "$DB_HOST" ]]; then PSQL+=( -h "$DB_HOST" ); fi
if [[ -n "$DB_PORT" ]]; then PSQL+=( -p "$DB_PORT" ); fi

if [[ ! -f "$FILE" ]]; then
  echo "ERROR: missing migration file: $FILE" >&2
  exit 1
fi

echo "== OOREP 0.21 FINALIZE: drop public.member.hash =="
echo "DB: name=$DB_NAME user=$DB_ADMIN_USER host=${DB_HOST:-<local-socket>} port=${DB_PORT:-<default>}"
echo
echo "WARNING: destructive schema change (drops public.member.hash)."
echo "Run ONLY after:"
echo "  - backup exists"
echo "  - IDP switched to auth.credentials join query and login verified"
echo "  - matching app deployed and verified"
echo
read -r -p "Type DROP_HASH to continue: " confirm
if [[ "$confirm" != "DROP_HASH" ]]; then
  echo "Aborted."
  exit 1
fi

echo ">> Applying 0007_drop_member_hash_column.sql"
"${PSQL[@]}" -f "$FILE"
echo "OK: 0007_drop_member_hash_column.sql"
echo "== Done. =="
