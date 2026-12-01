-- V57__exam_number_rename.sql - the 登记号 number family renames to 检查号 (user
-- ruling 2026-11-30: ONE name for the accession family end to end - the number IS
-- the 检查号/检查流水号; 登记 is the ACT, never the number's name).
--
-- The family anchors BY NAME end to end (the V12 discipline): the dict 1028 value,
-- number_rule.rule_type, and the kernel's issue token move TOGETHER - a partial
-- rename would silently resolve the family GLOBAL (the modality-scope resolution
-- falls back when the token misses). Idempotent: both UPDATEs re-run as row-count
-- no-ops once applied. Comment lines carry NO semicolons (the V36 lesson).

UPDATE public.dict_detail SET value = '检查号', update_time = CURRENT_TIMESTAMP
 WHERE ca_id = 1028 AND value = '登记号' AND deleted = 0;

UPDATE system.number_rule SET rule_type = '检查号', update_time = CURRENT_TIMESTAMP
 WHERE rule_type = '登记号' AND deleted = 0;
