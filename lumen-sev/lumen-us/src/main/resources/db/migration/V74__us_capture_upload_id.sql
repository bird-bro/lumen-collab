-- Video retry uploads are idempotent: the client generates one upload_id per recorded
-- Blob and repeats it until the server response is acknowledged (a response-lost retry
-- must not create a second pool row).
ALTER TABLE us_capture_file
    ADD COLUMN upload_id varchar(64);

CREATE UNIQUE INDEX uk_us_capture_file_upload
    ON us_capture_file (order_id, upload_id)
    WHERE upload_id IS NOT NULL AND deleted = 0;
