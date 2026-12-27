-- Extended features: colleges, availability, roommate, lease, auth extras

ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token VARCHAR(255);
ALTER TABLE users ADD COLUMN IF NOT EXISTS reset_token_expiry TIMESTAMP;
ALTER TABLE users ADD COLUMN IF NOT EXISTS banner_image TEXT;

ALTER TABLE notifications ADD COLUMN IF NOT EXISTS reference_id UUID;

CREATE TABLE colleges (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name VARCHAR(255) NOT NULL,
    city VARCHAR(255),
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE availability_slots (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    property_id UUID NOT NULL,
    slot_date DATE NOT NULL,
    status availability_status DEFAULT 'AVAILABLE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_slot_property FOREIGN KEY(property_id) REFERENCES properties(id) ON DELETE CASCADE,
    UNIQUE(property_id, slot_date)
);

CREATE TABLE roommate_profiles (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id UUID UNIQUE NOT NULL,
    budget_min DECIMAL(10,2),
    budget_max DECIMAL(10,2),
    preferred_city VARCHAR(255),
    gender_preference gender_preference DEFAULT 'ANY',
    lifestyle_notes TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_roommate_user FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE lease_agreements (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    booking_id UUID NOT NULL UNIQUE,
    document_url TEXT,
    terms TEXT,
    signed_by_student BOOLEAN DEFAULT FALSE,
    signed_by_landlord BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lease_booking FOREIGN KEY(booking_id) REFERENCES bookings(id) ON DELETE CASCADE
);

CREATE INDEX idx_colleges_city ON colleges(city);
CREATE INDEX idx_availability_property ON availability_slots(property_id);
CREATE INDEX idx_roommate_city ON roommate_profiles(preferred_city);

INSERT INTO colleges (name, city, latitude, longitude) VALUES
('Pulchowk Engineering Campus (IOE)', 'Lalitpur', 27.6788, 85.3183),
('Tribhuvan University (TU)', 'Kathmandu', 27.6766, 85.2788),
('Kathmandu University (KU)', 'Kavrepalanchok', 27.5825, 85.5097),
('Pokhara University', 'Pokhara', 28.2096, 83.9856),
('Khwopa Engineering College', 'Bhaktapur', 27.6710, 85.4298);
