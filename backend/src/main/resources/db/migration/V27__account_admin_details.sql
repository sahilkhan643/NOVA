ALTER TABLE users ADD COLUMN last_login_at TIMESTAMPTZ;

INSERT INTO user_profiles (user_id)
SELECT id FROM users
ON CONFLICT (user_id) DO NOTHING;
