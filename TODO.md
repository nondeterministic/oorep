# TODO

## Current status
- 0.20.x is the stable/release line; 0.21 is the branch for ongoing admin/auth/data-model work.
- Admin MVP exists (server-rendered, Play + Bootstrap): `/admin`, `/admin/users`, `/admin/users/:id`.
- Admin user actions implemented: field edits, ban/unban, admin toggle (self-revoke blocked), access edit, member-until edit, password reset (>=10 chars), hard delete (self/admin/Private blocked, confirmation required). User detail now also shows file/case counts.
- Migration scaffolding and local additive migrations exist under `backend/sql/migrations/` (0001-0006) + rollout checklist.
- Local DB has `meta` and `auth` schemas applied (see progress below). No prod rollout yet.

## Progress since 0.20.0 (local, 0.21)

### Done / in place (local)
- [x] Admin interface (server-rendered) with guarded routes and user management actions.
- [x] Banned-user defense in app: `getAuthenticatedUser()` rejects banned members.
- [x] Banned-user defense for IDP: recommended/switched query excludes `bannedsince` (must be applied in SimpleSAMLphp config).
- [x] Migration scaffolding (`backend/sql/migrations/README.md`, local-first workflow).
- [x] 0001 `meta` schema: `meta.terms_versions`, `meta.member_acceptances` (additive).
- [x] 0002 seeded current terms versions (privacy EN/DE 2021-01-29, impressum 2026-12-05).
- [x] 0003 backfilled member acceptances for existing members.
- [x] 0004 `auth` schema: `auth.credentials` + hash copy from `public.member.hash`.
- [x] App dual-writes password hashes to `public.member.hash` (compat) and `auth.credentials`.
- [x] Admin create-user records acceptances for all current `meta.terms_versions`.
- [x] Member hash no longer exposed in API JSON / no longer kept in DAO results / removed from shared `Member` model (Quill projection no longer reads hash).
- [x] 0005/0006 IDP cutover notes + least-privilege grant script for `oorep_user_idp`.
- [x] Rollout checklist: `backend/sql/migrations/ROLLOUT-0.21-auth-meta.md`.

### Partially done / transitional (important)
- [ ] **Dual hash storage is intentional for now:** `public.member.hash` is still present (NOT NULL) and still written for compatibility; `auth.credentials` is the new source of truth. Drop `public.member.hash` only after IDP cutover is verified everywhere and grants revoked (step 5).
- [ ] IDP config switched locally (works); prod not switched yet.
- [ ] 0006 grants may need to be applied as DB admin/superuser per environment.

## Next: DB separation / migrations (plan before implementation)

Goal: separate concerns by privilege and domain, while keeping production safe.

### Target separation
- **App/working data (public or app schema):** repertory/MM/case/file data and member profile/access fields needed by OOREP.
- **Auth schema (new):** credential storage (password hash / auth-only data), minimal grants for `oorep_user_idp`; no routine access for `oorep_user`.
- **Meta/legal schema (new):** terms/privacy policy versions + member acceptances; billing/membership metadata as needed.

### Suggested phased steps (each step should compile/test independently)

1. **Migration scaffolding (no DB behavior change)** — DONE (local)
   - Add `backend/sql/migrations/` convention and README for manual, versioned SQL scripts.
   - Document apply/verify/rollback workflow (backup first, test on prod-like clone, apply to prod).

2. **Meta/legal schema (additive)** — MOSTLY DONE (local)
   - [x] Create `meta` schema and versioned tables for terms/privacy documents and member acceptances.
   - [x] Seed current terms versions.
   - [ ] Add/confirm grants as needed (least privilege).
   - [ ] App flows for terms acceptance/audit (see step 6).

3. **Auth schema (additive, dual-read/write safe)** — MOSTLY DONE (local)
   - [x] Create `auth` schema/table for credentials keyed by `member_id`.
   - [x] Copy existing hashes from `public.member.hash`.
   - [x] Grant `oorep_user_idp` minimal SELECT on auth credential path (script prepared; apply per env).
   - [x] Update backend password write path to dual-write.
   - [x] Prepare IDP query switch (external config).

4. **App credential isolation** — MOSTLY DONE
   - [x] Remove app-side reads/exposure of `hash` from public member model/queries/API.
   - [x] Password updates write to auth schema (and compatibly to old location during transition).
   - [ ] Confirm no remaining code path expects `member.hash`.

5. **Cutover / cleanup** — PENDING (prod/verification)
   - [ ] Apply 0001-0004,0006 on prod-like clone then prod (see ROLLOUT checklist).
   - [ ] Switch IDP fully to auth schema query (include banned-user exclusion).
   - [ ] Verify login/password flows.
   - [ ] Revoke broad hash access from `public.member` / `oorep_user_idp` as appropriate.
   - [ ] Drop `public.member.hash` only after verification and backups.

6. **Membership/legal integration (later)**
   - [ ] Decide how `activity` maps to billing/subscription model.
   - [ ] Add admin/user flows for terms acceptance/audit (no external payment chain required; Patreon/manual linking is fine).
   - [ ] Define “current terms” selection rules (latest per `doc_type`?) and acceptance requirements.

## Extended TODOs (new)

### Admin / product
- [ ] Show per-user term acceptance status/history in admin user view.
- [ ] Add admin UI for managing terms versions (or keep DB-managed with scripts).
- [ ] Consider soft-delete/anonymization option for GDPR/audit (hard delete currently intentional).

### Limits / quotas (schema + app enforcement)
- [ ] Add system defaults: max files per user (e.g. 20), max cases per file (e.g. 20).
- [ ] Add per-user override (nullable) for max files / max cases per file (GitLab-style: default + override).
- [ ] Add versioned migration for quota fields/table.
- [ ] Enforce limits in backend create/add flows with clear errors.
- [ ] Show limits/usage in admin (and optionally user settings).

### Security / cleanup
- [ ] Rebuild/restart local app after latest code changes and retest login/create/password/ban.
- [ ] Ensure IDP config in all envs uses banned-user exclusion.
- [ ] After cutover: remove `public.member.hash` (separate migration, after backups/verification).
- [ ] (Optional, later) DB privilege hardening: document/tighten `oorep_user` grants (least privilege). Stronger option: move password updates to a `SECURITY DEFINER` function and revoke direct `auth.credentials` access from `oorep_user` (more involved; defer unless needed).

## Open questions / decisions
- Exact table names/columns for legal acceptances and terms versions (currently `meta.*`).
- Whether to keep `member` in `public` or move to `app` schema (probably keep in `public` initially to reduce churn).
- How IDP currently queries credentials in production; migration must preserve it. (Answered locally: SimpleSAMLphp sqlauth query.)
- Whether to represent active membership end as `NULL`/sentinel consistently (currently `activity.time_to` is NOT NULL in schema; UI treats far-future as lifetime).
- Hard-delete policy is implemented; confirm this remains desired vs. soft-delete for GDPR/audit cases.
- Quota defaults and whether limits apply to admins/private users differently.
