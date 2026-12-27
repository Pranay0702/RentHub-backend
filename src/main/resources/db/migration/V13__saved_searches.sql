-- Filters a student wants to hear about. Homes listed after checked_until have not been announced yet.
CREATE TABLE IF NOT EXISTS saved_searches (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id       UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name          VARCHAR(100) NOT NULL,
    filters       JSONB NOT NULL,
    email_alerts  BOOLEAN NOT NULL DEFAULT TRUE,
    checked_until TIMESTAMP NOT NULL,
    created_at    TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_saved_searches_user ON saved_searches(user_id, created_at DESC);
