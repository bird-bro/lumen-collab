-- The history-compare read's query index (us-report-workflow-sev batch 4, tasks
-- 4.2/4.3 - the tasks-1.1 patUid/name index deferral landing here per batch1-review
-- Minor#1: us_report carries NO patUid/name columns, the history path rides the
-- exam_order JOIN, so the indexes land on the ORDER aggregate once the join shape
-- existed).
-- The SELF arm (history?patUid=) drives exam_order through V1's
-- idx_exam_order_patient_uid, then us_report via the order_id unique index - no new
-- index needed. The SAME-NAME arm (history?name=) filters the exam-time patient
-- snapshot name - the jsonb text expression this index serves (partial over LIVE rows,
-- matching the @TableLogic filter every read carries and the
-- uk_exam_order_accession_live precedent).
CREATE INDEX idx_exam_order_patient_snapshot_name
    ON exam_order ((patient_snapshot->>'name'))
    WHERE deleted = 0;
