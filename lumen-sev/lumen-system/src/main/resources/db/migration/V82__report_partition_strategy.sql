-- V79__report_partition_strategy.sql - the per-modality report partition strategy
-- registry (report-partition-sev task 2.1; coordination doc 2026-12-30). The table
-- holds MERGE rows ONLY: a modality with no row resolves to SPLIT_ALL (the
-- no-configuration default), so the switch-off path DELETES the row and the table
-- never carries a SPLIT_ALL state. Zero physical FKs (zero-FK contract)
CREATE TABLE report_partition_strategy (
    id       serial PRIMARY KEY,
    modality varchar(16) NOT NULL,       -- dict-1024 modality token (per-modality scope)
    strategy varchar(16) NOT NULL,       -- MERGE_ALL | SPLIT_ALL (only MERGE rows persist)
    deleted  integer     NOT NULL DEFAULT 0,
    create_by  integer,
    create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by  integer,
    update_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_report_partition_strategy_token CHECK (strategy IN ('MERGE_ALL', 'SPLIT_ALL'))
);
CREATE UNIQUE INDEX uk_report_partition_strategy_live
    ON report_partition_strategy (modality) WHERE deleted = 0;
CREATE INDEX idx_report_partition_strategy_modality
    ON report_partition_strategy (modality) WHERE deleted = 0;

-- the console switch perms ride the ex-放号设置 leaf (the page the switch column lives
-- on; the leaf renames to 登记设置 in V80) - F nodes under the C leaf, idempotent
INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:slot:list' AND deleted = 0),
       'F', '报告划分查看', 'setting:partition:list', 4
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:partition:list' AND deleted = 0);

INSERT INTO system.menu_info (up_id, type, title, perms, sort)
SELECT (SELECT id FROM system.menu_info
         WHERE type = 'C' AND perms = 'setting:slot:list' AND deleted = 0),
       'F', '报告划分配置', 'setting:partition:update', 5
 WHERE NOT EXISTS (SELECT 1 FROM system.menu_info
                    WHERE type = 'F' AND perms = 'setting:partition:update' AND deleted = 0);
