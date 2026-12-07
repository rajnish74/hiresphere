ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS room_code VARCHAR(32);

UPDATE interviews
SET room_code = 'hs-' || substr(md5(id::text || '-' || created_at::text), 1, 4)
    || '-' || substr(md5(id::text || '-' || created_at::text), 5, 4)
WHERE room_code IS NULL;

UPDATE interviews
SET meeting_link = 'http://localhost:5173/interview-room/' || room_code
WHERE meeting_link IS NULL OR meeting_link LIKE '%/interview-room/%';

ALTER TABLE interviews
    ALTER COLUMN room_code SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_interviews_room_code ON interviews (room_code);