-- Prevent null room counts from crashing property search/API responses
UPDATE properties SET total_rooms = 0 WHERE total_rooms IS NULL;
UPDATE properties SET available_rooms = 0 WHERE available_rooms IS NULL;

ALTER TABLE properties ALTER COLUMN total_rooms SET DEFAULT 0;
ALTER TABLE properties ALTER COLUMN available_rooms SET DEFAULT 0;
