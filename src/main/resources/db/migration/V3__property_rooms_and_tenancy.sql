-- Per-listing rooms + lease duration + landlord vacate notices (7–30 days)

CREATE TABLE property_rooms (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    property_id UUID NOT NULL,
    room_label VARCHAR(100) NOT NULL,
    room_number VARCHAR(50),
    floor_label VARCHAR(50),
    rent_amount DECIMAL(10,2),
    description TEXT,
    availability_status availability_status DEFAULT 'AVAILABLE',
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_room_property FOREIGN KEY(property_id) REFERENCES properties(id) ON DELETE CASCADE,
    UNIQUE(property_id, room_label)
);

CREATE INDEX idx_property_rooms_property ON property_rooms(property_id);
CREATE INDEX idx_property_rooms_status ON property_rooms(availability_status);

ALTER TABLE bookings ADD COLUMN IF NOT EXISTS room_id UUID;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS duration_months INTEGER;
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS lease_end_date DATE;

ALTER TABLE bookings
    ADD CONSTRAINT fk_booking_room FOREIGN KEY(room_id) REFERENCES property_rooms(id) ON DELETE SET NULL;

CREATE TABLE tenancy_notices (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    booking_id UUID NOT NULL UNIQUE,
    notice_message TEXT NOT NULL,
    notice_days INTEGER NOT NULL CHECK (notice_days >= 7 AND notice_days <= 30),
    vacate_date DATE NOT NULL,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notice_booking FOREIGN KEY(booking_id) REFERENCES bookings(id) ON DELETE CASCADE
);

CREATE INDEX idx_tenancy_notices_vacate ON tenancy_notices(vacate_date) WHERE status = 'ACTIVE';
