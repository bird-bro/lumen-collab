-- V62__us_report_domain.sql - the US report-domain tables (us-report-workflow-sev
-- batch 1, task 1.1, design.md 表结构段, specs/exam-report "Report Content Model" /
-- "Capture Staging Pool" / "Report Image Paste and Ordering"). Three tables in the us
-- schema under the us ledger's live tail (V61 applied, V62 next):
--   us_report       - the per-order report instance: orderId UNIQUE 1:1, the content
--                     jsonb v1 document with its GIN index, the kernel status token
--                     TEXT (REGISTERED/IN_EXAM/IN_DIAGNOSIS/COMPLETED/PRINTED - the
--                     instance never stores a cancel token of its own, a cancelled
--                     order moves its ORDER token alone), the enter-lock pair
--                     (lock_owner_uid/lock_at), the submit-sign pair (signed_by =
--                     报告医师, signed_at = 诊断时间 - US one-level 提交即签)
--   us_report_image - the ordered formal paste set (报告贴图): number_no drives the
--                     future print layout, (capture_file_id, report_id) is the paste
--                     idempotence key
--   us_capture_file - the capture staging pool (采图临时池, the EIS order_file staging
--                     counterpart): written on the 免锁旁路 - never touches the
--                     report lock
-- House DDL rules honored: the EntityBase audit block on EVERY table (deleted/
-- create_by/create_time/update_by/update_time - the MetaObjectConfig fill set, the
-- house iron rule for tables even where the pool flows hard-delete), serial integer
-- ids, logical references with NO physical FK (the kernel shape), varchar text for
-- token/mime columns, COMMENT LINES CARRY NO SEMICOLONS (the re-execution tests split
-- statements on the semicolon character after stripping comment lines - the V36 house
-- lesson). Indexes are EXACTLY the batch's set: the content GIN, the two query paths
-- (capture order_id, image report_id+number_no), the order anchor UNIQUE, and the
-- paste pair as a LIVE-ROW PARTIAL unique index (the V1 uk_exam_order_accession_live
-- shape - unpin and the staging-file cascade hard-delete rows, so dead-row history
-- must never block a re-paste of the same staging file). No data seeds (the perms
-- family is V63).

CREATE TABLE us_report (
    id             serial PRIMARY KEY,
    order_id       integer      NOT NULL UNIQUE,   -- the 1:1 order anchor (logical, no FK)
    content        jsonb,                          -- the v1 content document (typed handler)
    status         varchar(32)  NOT NULL,          -- the kernel token text (no cancel token)
    lock_owner_uid integer,                        -- the enter-lock owner uid (NULL = free)
    lock_at        timestamp,                      -- the lock acquisition moment
    signed_by      integer,                        -- 报告医师 uid (submit = sign)
    signed_at      timestamp,                      -- 诊断时间 (the submit moment)
    deleted        integer      NOT NULL DEFAULT 0,
    create_by      integer,
    create_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by      integer,
    update_time    timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_us_report_content_gin ON us_report USING gin (content);

CREATE TABLE us_report_image (
    id              serial PRIMARY KEY,
    report_id       integer      NOT NULL,          -- the owning report row (logical)
    capture_file_id integer      NOT NULL,          -- the staged source file (logical)
    url             varchar(255),                   -- the image fetch url
    number_no       integer      NOT NULL,          -- the print-layout sequence (1..N)
    deleted         integer      NOT NULL DEFAULT 0,
    create_by       integer,
    create_time     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by       integer,
    update_time     timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_us_report_image_pair ON us_report_image (capture_file_id, report_id) WHERE deleted = 0;
CREATE INDEX idx_us_report_image_number ON us_report_image (report_id, number_no);

CREATE TABLE us_capture_file (
    id          serial PRIMARY KEY,
    order_id    integer      NOT NULL,             -- the owning order (logical, no FK)
    url         varchar(255),                      -- the fetch url
    mime        varchar(64),                       -- image/png or image/jpeg
    file_name   varchar(255),                      -- the original display name
    deleted     integer      NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   integer,
    update_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_us_capture_file_order ON us_capture_file (order_id);
