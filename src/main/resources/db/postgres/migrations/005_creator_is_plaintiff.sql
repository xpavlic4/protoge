-- Migration 005: the creator of a case is its plaintiff (before: its judge).
--
-- Run once against an existing database, e.g.:
--   psql "$POSTGRES_URL" -v ON_ERROR_STOP=1 -f src/main/resources/db/postgres/migrations/005_creator_is_plaintiff.sql
--
-- Only cases whose creator currently holds ROLE_JUDGE are touched, so the script is
-- idempotent (safe to run again). Data change only; the schema stays the same.
--
-- WARNING: on such a case another user holding ROLE_PLAINTIFF is REMOVED and loses
-- access. To see who that is before running:
--   SELECT p.case_id, p.user_id FROM user_roles p
--   JOIN roles rp ON rp.id = p.role_id AND rp.name = 'ROLE_PLAINTIFF'
--   JOIN cases c ON c.id = p.case_id
--   JOIN user_roles j ON j.case_id = c.id AND j.user_id = c.user_id
--   JOIN roles rj ON rj.id = j.role_id AND rj.name = 'ROLE_JUDGE';

BEGIN;

-- 1. remove the other plaintiff (must run while the creator is still the judge)
DELETE FROM user_roles p
USING roles rp, cases c, user_roles j, roles rj
WHERE rp.id = p.role_id AND rp.name = 'ROLE_PLAINTIFF'
  AND c.id = p.case_id
  AND j.case_id = c.id AND j.user_id = c.user_id
  AND rj.id = j.role_id AND rj.name = 'ROLE_JUDGE';

-- 2. the creator becomes the plaintiff
UPDATE user_roles j
SET role_id = (SELECT id FROM roles WHERE name = 'ROLE_PLAINTIFF')
FROM cases c
WHERE c.id = j.case_id AND j.user_id = c.user_id
  AND j.role_id = (SELECT id FROM roles WHERE name = 'ROLE_JUDGE');

COMMIT;
