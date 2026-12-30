-- V76__body_lesion_tag_config.sql - the per-body tag palette (BLUE/GREEN/AMBER).
CREATE TABLE exam_body_lesion_tag (
    id          serial PRIMARY KEY,
    body_id     integer       NOT NULL,
    tag_name    varchar(64)   NOT NULL,
    tag_color   varchar(16)   NOT NULL,
    coord_x     numeric(5, 2) NOT NULL,
    coord_y     numeric(5, 2) NOT NULL,
    sort_no     integer       NOT NULL DEFAULT 0,
    deleted     integer       NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   integer,
    update_time timestamp     NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_exam_body_lesion_tag_live
    ON exam_body_lesion_tag (body_id, tag_name) WHERE deleted = 0;
CREATE INDEX idx_exam_body_lesion_tag_body
    ON exam_body_lesion_tag (body_id, sort_no, id) WHERE deleted = 0;
