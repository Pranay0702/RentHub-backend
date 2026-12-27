-- Profile: about / bio text
ALTER TABLE users ADD COLUMN IF NOT EXISTS bio TEXT;
UPDATE users SET phone = NULL WHERE TRIM(phone) = '';

-- Properties: bedroom count is not the same thing as the number of rentable rooms.
ALTER TABLE properties ADD COLUMN IF NOT EXISTS bedrooms INTEGER;
UPDATE properties SET bedrooms = total_rooms WHERE bedrooms IS NULL AND total_rooms > 0;

-- Landlord soft-delete, separate from admin moderation
ALTER TABLE properties ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE properties SET is_deleted = TRUE WHERE is_active = FALSE AND admin_rejected = FALSE;

-- A removed room must not block its label from being used again
ALTER TABLE property_rooms DROP CONSTRAINT IF EXISTS property_rooms_property_id_room_label_key;
CREATE UNIQUE INDEX IF NOT EXISTS uq_active_room_label
    ON property_rooms(property_id, LOWER(room_label)) WHERE is_active;

-- Leases: record when each party signed
ALTER TABLE lease_agreements ADD COLUMN IF NOT EXISTS student_signed_at TIMESTAMP;
ALTER TABLE lease_agreements ADD COLUMN IF NOT EXISTS landlord_signed_at TIMESTAMP;

-- Verification: reviewer feedback
ALTER TABLE verification_requests ADD COLUMN IF NOT EXISTS review_note TEXT;
ALTER TABLE verification_requests ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP;

-- Messaging: property context is optional (e.g. two prospective roommates)
ALTER TABLE conversations ALTER COLUMN property_id DROP NOT NULL;

-- Payments: at most one successful payment per booking, unique references
CREATE UNIQUE INDEX IF NOT EXISTS uq_payment_success_per_booking
    ON payments(booking_id) WHERE payment_status = 'SUCCESS';

CREATE INDEX IF NOT EXISTS idx_bookings_property ON bookings(property_id);
CREATE INDEX IF NOT EXISTS idx_bookings_room ON bookings(room_id);
CREATE INDEX IF NOT EXISTS idx_properties_landlord ON properties(landlord_id);
CREATE INDEX IF NOT EXISTS idx_property_views_property ON property_views(property_id);
CREATE INDEX IF NOT EXISTS idx_search_history_user ON search_history(user_id, searched_at DESC);
