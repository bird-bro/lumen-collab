-- V72__rep_temp_body_anchor_fk_drop.sql - the setting schema's zero-FK contract
-- (SettingSchemaSeedTests - references are service-enforced) outranks the V71
-- physical FK. The body anchor stays service-validated (guardBodyAnchor checks
-- existence, enable and modality on every write). Replay-safe via DROP IF EXISTS
-- - fresh installs converge (V71 creates then V72 drops), applied databases
-- converge (the constraint goes away).
ALTER TABLE system.rep_temp
    DROP CONSTRAINT IF EXISTS rep_temp_body_id_fkey;
