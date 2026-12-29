-- V75__body_map_config.sql - one live base-map row per body; body_id is logical.
CREATE TABLE exam_body_map (
    id         serial PRIMARY KEY,
    body_id    integer      NOT NULL,
    image_url  varchar(255) NOT NULL,
    deleted    integer      NOT NULL DEFAULT 0,
    create_by  integer,
    create_time timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by  integer,
    update_time timestamp   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX uk_exam_body_map_live
    ON exam_body_map (body_id) WHERE deleted = 0;
CREATE INDEX idx_exam_body_map_body
    ON exam_body_map (body_id) WHERE deleted = 0;
