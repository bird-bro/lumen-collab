-- V71__rep_temp_body_anchor.sql - the template-tree auto-expansion anchor
-- (us-template-body-expand 2026-12-21): rep_temp.body_id (nullable - ONLY public
-- folder rows flag=0/type=1 bind it, service-enforced; template/private rows refuse)
-- references exam_body (id) and replaces EIS's read-time name matching. The FK is
-- physical per design D6 (V1/V17/V18 house style) - exam_body deletes are logical
-- (enable flag), so anchors stay resolvable. No index: the table is small and the
-- expand-keys query runs per report open.
-- IDEMPOTENCE: IF NOT EXISTS - re-runs converge (V68 discipline; comment lines
-- carry NO semicolons).

ALTER TABLE system.rep_temp
    ADD COLUMN IF NOT EXISTS body_id integer REFERENCES exam_body (id);
