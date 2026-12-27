ALTER TABLE properties ADD COLUMN IF NOT EXISTS area_sq_ft INTEGER;

UPDATE properties SET area_sq_ft = 0 WHERE area_sq_ft IS NULL;
