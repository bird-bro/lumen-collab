-- V5__exam_order_device_snapshot.sql - the kernel device-snapshot DDL (user ruling
-- 2026-12-08, the direct small-change lane). This is the KERNEL SOURCE file -
-- department services vendor-copy it into their own ledgers (the V4 -> us V65
-- precedent).
--
-- exam_order gains the device snapshot device_id INT NULL + device_name VARCHAR(128)
-- NULL: WHICH device the room carried at the last registration/amend, snapshotted at
-- WRITE time - never a read-time room-to-device join, whose answer would drift with
-- later rebinds and rewrite history. The stamp points are the registering service's
-- surface (create both entry branches + the amend's room re-point); NULL, not
-- NOT NULL DEFAULT - an unbound room and legacy rows read NULL and still load. The
-- name width rides org_device's DDL (varchar(128), system V27).
--
-- House DDL rules honored here: no physical FK (the kernel no-physical-FK rule), and
-- COMMENT LINES CARRY NO SEMICOLONS (the V36 house lesson).
ALTER TABLE exam_order ADD COLUMN device_id INT NULL;
ALTER TABLE exam_order ADD COLUMN device_name VARCHAR(128) NULL;
