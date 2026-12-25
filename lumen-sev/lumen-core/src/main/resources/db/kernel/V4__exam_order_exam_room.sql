-- V4__exam_order_exam_room.sql - the kernel exam-room anchor DDL (us-order-exam-room-sev
-- task 1.3; coordination parent openspec/coordination/us-order-exam-room.md, user ruling
-- 2026-11-26 检查室必选). This is the KERNEL SOURCE file - department services vendor-copy
-- it into their own ledgers (the V3 -> us V6 precedent).
--
-- exam_order gains the exam-room anchor room_id BIGINT NULL: WHERE the exam happens,
-- chosen at creation and stamped on both entry branches - never derived. NULL, not
-- NOT NULL DEFAULT: there is no natural default room and no backfill story for legacy
-- rows; the CREATE-TIME requirement (the room must be supplied and validated: exists,
-- enabled, belongs to the station's department) is a SURFACE rule owned by the
-- registering service, not a column rule - legacy rows read NULL and still load. The
-- display layer resolves the name by join at read time (dangling id -> NULL name).
--
-- House DDL rules honored here: BIGINT logical reference (no physical FK - the kernel
-- no-physical-FK rule), and COMMENT LINES CARRY NO SEMICOLONS (the V36 house lesson).

ALTER TABLE exam_order ADD COLUMN IF NOT EXISTS room_id BIGINT NULL;
