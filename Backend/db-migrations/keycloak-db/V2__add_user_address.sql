-- Run against keycloak_db, which stores the application user profiles.
ALTER TABLE public.app_users ADD COLUMN IF NOT EXISTS address VARCHAR(1000);
