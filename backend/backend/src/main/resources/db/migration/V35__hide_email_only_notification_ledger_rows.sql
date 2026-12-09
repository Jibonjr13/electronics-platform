ALTER TABLE app_notifications
    ADD COLUMN visible_in_app BOOLEAN NOT NULL DEFAULT TRUE;
