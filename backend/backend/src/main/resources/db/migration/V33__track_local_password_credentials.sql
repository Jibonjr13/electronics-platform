ALTER TABLE users
    ADD COLUMN local_password_set BOOLEAN NOT NULL DEFAULT TRUE;

-- Conservatively require password recovery for existing Google-only accounts
-- that have never recorded a local password change.
UPDATE users u
SET u.local_password_set = FALSE
WHERE u.password_changed_at IS NULL
  AND EXISTS (
      SELECT 1 FROM user_auth_providers p
      WHERE p.user_id = u.id AND p.provider = 'GOOGLE'
  )
  AND NOT EXISTS (
      SELECT 1 FROM user_auth_providers p
      WHERE p.user_id = u.id AND p.provider <> 'GOOGLE'
  );
