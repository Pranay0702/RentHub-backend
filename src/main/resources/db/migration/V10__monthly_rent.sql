-- Rent is paid month by month: month 1 is due on the move-in date, month 2 a month later, and so on.
ALTER TABLE payments ADD COLUMN IF NOT EXISTS month_number INTEGER NOT NULL DEFAULT 1;

DROP INDEX IF EXISTS uq_payment_success_per_booking;
CREATE UNIQUE INDEX IF NOT EXISTS uq_payment_success_per_month
    ON payments(booking_id, month_number) WHERE payment_status = 'SUCCESS';

-- Due date the tenant was last reminded about, so each month is announced once
ALTER TABLE bookings ADD COLUMN IF NOT EXISTS rent_reminded_for DATE;
