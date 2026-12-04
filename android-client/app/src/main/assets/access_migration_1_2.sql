ALTER TABLE security_events ADD COLUMN before_state TEXT NOT NULL DEFAULT '{}';
ALTER TABLE security_events ADD COLUMN after_state TEXT NOT NULL DEFAULT '{}';
