# Database migrations (manual, versioned SQL)

This project does **not** use Play evolutions (disabled; past prod issues). All schema/data changes that affect the database must be done via **explicit, versioned SQL scripts** committed in this directory (or an agreed equivalent), applied in order.

## Goals / constraints (from AGENTS.md)

- No ad hoc schema drift. Every change needs a reviewed, versioned SQL script applied in order.
- **Preserve** `member`/auth-related data and existing grants/expectations around `member(member_id, member_name, hash)` unless a migration explicitly and safely replaces them.
- Prefer **additive, phased** migrations with rollback/compatibility in mind (especially auth/IdP).
- Admin/destructive behavior and security notes in repo docs still apply; migrations must not weaken least-privilege intent.

## Local-first workflow (current practice)

We develop and validate migrations **locally first**. Applying to production is the **last step**.

1. **Work from a known base**
   - Use a local PostgreSQL database (commonly `oorep`, e.g. port `5001` in dev) or restore from an existing local backup/snapshot you trust.
   - Keep backups of any local DB state you care about before applying new scripts.

2. **Author a new migration script**
   - Add a new file in this directory with a clear, ordered name, e.g. `0001_short_description.sql`, `0002_....sql` (zero-padded numeric prefix recommended so lexicographic order == apply order).
   - One logical change per script when practical. Put comments at the top: purpose, date/author, any preconditions, and whether it is reversible (and how).
   - Write idempotent-safe patterns only if necessary; otherwise document that the script is meant to run once.

3. **Apply locally**
   - Apply scripts in filename order to your local DB using `psql` (or your standard tool). Example pattern:
     - `psql "postgresql://USER:PASS@HOST:PORT/DBNAME" -f backend/sql/migrations/0001_....sql`
   - Record locally what you applied (simple log in commit messages or a private note) so environments stay understandable.

4. **Verify locally**
   - Run the app (`sbt "backend/compile"` and relevant runtime checks) against the migrated local DB.
   - Verify data integrity for preserved areas (e.g. `member`, auth-related tables/grants as they exist today) and that new objects/grants match intent.

5. **Iterate**
   - If something is wrong, fix forward with a new migration script when safe, or restore from your local backup and adjust—prefer new scripts committed in order over editing already-applied historical scripts in shared history.

## Production apply (later, final step)

When ready to roll out to production, follow the careful sequence (do **not** skip):

1. **Backup production DB** (full backup/snapshot as per your ops process).
2. **Test on a prod-like clone locally**: restore a recent prod backup into a local/test Postgres, apply the **same** migration scripts in order, verify app behavior and data.
3. **Apply the same scripts to production** in order during an appropriate maintenance/window as needed.
4. **Verify** in production (smoke tests, critical queries, logs).
5. **Deploy matching application code** that expects the new schema/state.

Never copy an entire local dev database over production. Production contains live member/case/file data.

## Notes

- If a migration touches credentials/auth (`member.hash`, IDP-facing behavior, new `auth` schema, grants), treat as high risk: document compatibility steps, prefer dual-read/write phases when applicable, and double-check grants (`oorep_user`, `oorep_user_idp`) match least privilege.
- For “legal/billing” or other new schemas planned in `TODO.md`, use the same script-per-step approach once implemented.
