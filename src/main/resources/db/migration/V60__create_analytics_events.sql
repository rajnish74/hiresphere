CREATE TABLE IF NOT EXISTS analytics_events (
                                                id          BIGSERIAL PRIMARY KEY,
                                                visitor_id  VARCHAR(64)  NOT NULL,
    session_id  VARCHAR(64)  NOT NULL,
    user_id     BIGINT,
    user_role   VARCHAR(24)  NOT NULL DEFAULT 'ANON',
    event_type  VARCHAR(40)  NOT NULL DEFAULT 'PAGE_VIEW',
    path        VARCHAR(200) NOT NULL DEFAULT '/',
    device_type VARCHAR(16)  NOT NULL DEFAULT 'DESKTOP',
    referrer    VARCHAR(200),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
    );

CREATE INDEX IF NOT EXISTS idx_analytics_created_event
    ON analytics_events (created_at DESC, event_type);

CREATE INDEX IF NOT EXISTS idx_analytics_visitor_created
    ON analytics_events (visitor_id, created_at);

CREATE INDEX IF NOT EXISTS idx_analytics_path_created
    ON analytics_events (path, created_at DESC);
