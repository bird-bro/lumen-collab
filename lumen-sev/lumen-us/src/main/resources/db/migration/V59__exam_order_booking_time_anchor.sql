-- V59__exam_order_booking_time_anchor.sql - us-walkin-exam-anchor task 2.4 (user
-- ruling 2026-12-01: booking_time is the FIXED 检查时间 column - the diagnosis
-- worklist queries it directly, never a COALESCE expression)
--
-- booking_time becomes TOTAL: the walk-in create branch stamps the registration
-- moment from now on and the amendment's 清约 re-stamps create_time (never NULL
-- again); this migration backfills every legacy NULL so the column-based query
-- sees pre-ruling walk-ins too. No DDL shape change - data backfill only.
--
-- House DDL rules honored here: COMMENT LINES CARRY NO SEMICOLONS (the V36 house
-- lesson).

UPDATE exam_order SET booking_time = create_time WHERE booking_time IS NULL;
