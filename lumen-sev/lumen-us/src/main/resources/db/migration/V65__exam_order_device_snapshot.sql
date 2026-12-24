-- The device snapshot (user ruling 2026-12-08): WHICH device the room carried at
-- the last registration/amend lands ON THE ORDER (the write-time snapshot) - never
-- a read-time room→device join, whose answer would drift with later rebinds and
-- rewrite history. The stamp points: registration create (both entry branches) and
-- the amend's room re-point; a room without a bound device writes NULL (explicit-set
-- on amend so an unbind CLEARS the snapshot). Legacy rows read NULL and still load.
-- Name width rides the org_device DDL (varchar(128), V27).
ALTER TABLE exam_order ADD COLUMN device_id INT NULL;
ALTER TABLE exam_order ADD COLUMN device_name VARCHAR(128) NULL;
