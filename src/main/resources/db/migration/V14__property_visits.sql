-- A student asks to see a home before renting it
CREATE TABLE IF NOT EXISTS property_visits (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    property_id  UUID NOT NULL REFERENCES properties(id) ON DELETE CASCADE,
    student_id   UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    visit_at     TIMESTAMPTZ NOT NULL,
    status       VARCHAR(20) NOT NULL DEFAULT 'REQUESTED'
                 CHECK (status IN ('REQUESTED', 'PROPOSED', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'COMPLETED', 'EXPIRED')),
    student_note TEXT,
    landlord_note TEXT,
    reminded     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP NOT NULL DEFAULT NOW()
);

-- One open visit per student and home
CREATE UNIQUE INDEX IF NOT EXISTS uq_open_visit ON property_visits(property_id, student_id)
    WHERE status IN ('REQUESTED', 'PROPOSED', 'ACCEPTED');
CREATE INDEX IF NOT EXISTS idx_visits_student ON property_visits(student_id, visit_at DESC);
CREATE INDEX IF NOT EXISTS idx_visits_open ON property_visits(visit_at)
    WHERE status IN ('REQUESTED', 'PROPOSED', 'ACCEPTED');
