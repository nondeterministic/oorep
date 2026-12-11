# Rollout checklist (0.21 auth/meta) — local done, prod later

Purpose: safe rollout of the additive meta/auth DB changes + IDP cutover.  
Rule: **do not copy local DB to prod**. Apply the same versioned scripts to prod, in order.

## Status (local dev)

- [x] 0001 `meta` schema + tables created locally
- [x] 0002 seeded current terms versions locally (privacy EN/DE, impressum)
- [x] 0003 backfilled member acceptances locally
- [x] 0004 `auth.credentials` created + hashes copied locally
- [x] 0005/0006 IDP grant/cutover notes/scripts prepared
- [x] 0007 drops legacy `public.member.hash` (local applied; coordinated with code)
- [x] App code: admin-created users get term acceptances; member hash not exposed in API; hash removed from model/DAO; passwords stored in `auth.credentials` only
- [ ] Changes committed/pushed as desired (verify git state)
- [ ] Prod rollout (below)

## Before prod rollout

- [ ] Confirm prod DB backup/snapshot procedure is ready (full backup).
- [ ] Confirm you have a recent prod backup available for a local restore test.
- [ ] Confirm prod has roles/users as expected: `oorep_user`, `oorep_user_idp`.
- [ ] Confirm IDP (SimpleSAMLphp) config location on prod and current query.
- [ ] Deploy window / maintenance note ready (IDP config switch is a coordinated step).

## Prod rollout (in order)

1. [ ] **Backup prod DB** (required).
2. [ ] **Test on prod-like clone locally** (restore prod backup locally):
   - [ ] Apply `0001_create_meta_schema.sql`
   - [ ] Apply `0002_seed_terms_versions.sql`
   - [ ] Apply `0003_backfill_member_acceptances.sql` (review `accepted_at` semantics)
   - [ ] Apply `0004_create_auth_schema.sql`
   - [ ] Apply `0006_grant_oorep_user_idp_auth_access.sql` as DB admin/superuser
   - [ ] Verify tables/data/grants (see verification below)
3. [ ] **Apply same scripts to prod** (same order):
   - [ ] 0001
   - [ ] 0002
   - [ ] 0003
   - [ ] 0004
   - [ ] 0006 (as DB admin/superuser)
4. [ ] **Switch IDP config on prod** (SimpleSAMLphp `authsources.php`) to the join query:
   ```sql
   SELECT * FROM (
     SELECT m.member_id AS userid, m.member_name, (c.hash = crypt(:password, c.hash)) AS pswmatch
     FROM public.member m
     JOIN auth.credentials c ON c.member_id = m.member_id
     WHERE m.member_name = :username
       AND (m.bannedsince IS NULL OR m.bannedsince = '')
   ) AS results WHERE pswmatch = TRUE;
   ```
5. [ ] **Verify login/auth** on prod (real login test).
6. [ ] **Deploy matching app code** (includes dual-write + no-hash exposure/model changes).
7. [ ] **Apply 0007** (drop `public.member.hash`) only after IDP+app verified (can be same maintenance window).
8. [ ] **Post-deploy verification** (see below).

## Verification

- [ ] `meta.terms_versions` has the 3 current rows (privacy EN/DE, impressum).
- [ ] `meta.member_acceptances` has rows for existing members (as intended).
- [ ] `auth.credentials` row count matches members with passwords.
- [ ] IDP login works with new query.
- [ ] Admin create-user creates term acceptances.
- [ ] Password change works and updates `auth.credentials` (and still updates `public.member.hash` during transition).
- [ ] `GET /api/sec/settings?memberId=...` JSON contains no `hash`.

## After verification (cleanup)

- [ ] Revoke old hash access from `oorep_user_idp` on `public.member` (if any remains; column drop removes it).
- [ ] Confirm no systems depend on `public.member.hash`.
- [ ] Update docs/migrations to mark cutover complete.

## Notes / risks

- IDP config is external to app code; switch it deliberately and test login immediately.
- `public.member.hash` remains NOT NULL for now; app inserts placeholder and then dual-writes real hash.
- 0003 uses `now()` for `accepted_at`; review if historical acceptance dates are required.
- Keep `oorep_user_idp` least-privilege at all times.
