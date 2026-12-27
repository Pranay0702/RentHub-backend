-- Replace Pulchowk / Khwopa with Islington, Herald, Itahari International
DELETE FROM colleges
WHERE name IN (
    'Pulchowk Engineering Campus (IOE)',
    'Khwopa Engineering College'
);

INSERT INTO colleges (name, city, latitude, longitude)
SELECT 'Islington College', 'Kathmandu', 27.7097, 85.3256
WHERE NOT EXISTS (SELECT 1 FROM colleges WHERE name = 'Islington College');

INSERT INTO colleges (name, city, latitude, longitude)
SELECT 'Herald College Kathmandu', 'Kathmandu', 27.7124, 85.3228
WHERE NOT EXISTS (SELECT 1 FROM colleges WHERE name = 'Herald College Kathmandu');

INSERT INTO colleges (name, city, latitude, longitude)
SELECT 'Itahari International College', 'Itahari', 26.6619, 87.2742
WHERE NOT EXISTS (SELECT 1 FROM colleges WHERE name = 'Itahari International College');
