-- Login audit emails may be as long as users.email. Safe to run repeatedly.
ALTER TABLE IF EXISTS audits ALTER COLUMN email TYPE VARCHAR(255);
