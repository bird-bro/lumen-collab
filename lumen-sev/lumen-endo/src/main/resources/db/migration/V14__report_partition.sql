-- V9__report_partition.sql - the coverage partition retires the per-order single
-- report (report-partition-sev task 1.1): both report tables gain the NOT NULL jsonb
-- item_ids partition and the 1:1 order-anchor UNIQUE constraints are dropped
-- (report-partition coordination doc, 2026-12-30 - default split, merge on explicit
-- row). K >= 1 report rows per order cover the order's exam_items exactly once
-- (service-layer validation, zero physical FKs)
-- Backfill: every pre-existing row covered its order's FULL item set, so item_ids
-- extracts the order's full item id array from exam_order.exam_items (the serialized
-- ExamItemRef camelCase shape); the empty-item defensive case lands an empty array

ALTER TABLE exam_report ADD COLUMN item_ids jsonb;
ALTER TABLE exam_report_document ADD COLUMN item_ids jsonb;

UPDATE exam_report r
SET item_ids = COALESCE((SELECT jsonb_path_query_array(o.exam_items, '$[*].itemId')
                         FROM exam_order o WHERE o.id = r.order_id), '[]'::jsonb);
UPDATE exam_report_document d
SET item_ids = COALESCE((SELECT jsonb_path_query_array(o.exam_items, '$[*].itemId')
                         FROM exam_order o WHERE o.id = d.order_id), '[]'::jsonb);

ALTER TABLE exam_report ALTER COLUMN item_ids SET NOT NULL;
ALTER TABLE exam_report_document ALTER COLUMN item_ids SET NOT NULL;

-- the 1:1 anchors retire: auto-named UNIQUEs on order_id. The us ledger's
-- exam_report_document kept its PRE-RENAME constraint name (us_report_order_id_key)
-- through the V80 table rename - probe BOTH names with IF EXISTS (a no-op where the
-- name is absent) so this file stays byte-identical across kernel + department
-- ledgers (kernel-ddl-ledger-versioning D11)
ALTER TABLE exam_report DROP CONSTRAINT IF EXISTS exam_report_order_id_key;
ALTER TABLE exam_report_document DROP CONSTRAINT IF EXISTS exam_report_document_order_id_key;
ALTER TABLE exam_report_document DROP CONSTRAINT IF EXISTS us_report_order_id_key;
