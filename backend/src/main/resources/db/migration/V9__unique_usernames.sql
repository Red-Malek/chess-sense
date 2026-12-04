-- Usernames are shown publicly and used to sign up: unique, ignoring case.
CREATE UNIQUE INDEX ux_users_username_lower ON users (lower(username));
