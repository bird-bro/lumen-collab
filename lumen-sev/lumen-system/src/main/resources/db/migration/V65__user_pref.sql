-- V65__user_pref.sql - the generic per-user preference store (report-print-template
-- task 2.1, design D6): one KV table every per-account UI preference may persist
-- against - user_id + pref_key + pref_value. Keys are a SERVER-SIDE registry
-- (UserPrefRegistry): PUT rejects unregistered keys and values outside the key's
-- allowed set; an absent row reads as null (the client applies the key's documented
-- default, 14 for us.report.editorFontSize). Print font sizes come only from the
-- template config - this store never feeds the renderer (design D6 decoupling).
--
-- Conventions: serial Integer PK, EntityBase audit tail, zero physical FKs (user_id
-- is the logical user_info reference). UNIQUE (user_id, pref_key): one row per
-- user+key - PUT upserts and nothing in this domain ever soft-deletes a row, so the
-- plain unique carries no partial clause. IDEMPOTENCE: CREATE TABLE IF NOT EXISTS /
-- CREATE UNIQUE INDEX IF NOT EXISTS. COMMENT LINES CARRY NO SEMICOLONS.

CREATE TABLE IF NOT EXISTS user_pref (
    id          serial PRIMARY KEY,
    user_id     integer      NOT NULL,   -- 归属用户 (user_info.uid 逻辑引用，无物理 FK)
    pref_key    varchar(64)  NOT NULL,   -- 偏好键 (服务端注册表成员)
    pref_value  varchar(128) NOT NULL,   -- 偏好值 (注册表允许集内的字符串形态)
    deleted     integer      NOT NULL DEFAULT 0,
    create_by   integer,
    create_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by   integer,
    update_time timestamp    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS user_pref_uid_key_uidx
    ON user_pref (user_id, pref_key);
