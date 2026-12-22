-- V73__body_tree_merge.sql - the body dictionary unifies into ONE pure tree
-- (body-tree-unify design D1): every live exam_body_group row becomes a top-level
-- exam_body node (modality/name/sort/enable carried, up_id NULL), each body re-parents
-- under ITS group's node (join keyed on the node's group_id marker - a name join could
-- cross-match a deleted/live same-name pair, which the live-only partial unique index
-- permits), then group_id and the table retire. Bodies of DELETED groups keep their
-- shape - no node exists for them, so top-level ones stay top-level and nested ones
-- stay under their parent body. The new nodes carry group_id = their group's id only
-- to satisfy the column's NOT NULL before step 4 drops it (and it keys the re-parent).
--
-- Statement-level replay guards: the node INSERT keys on the __v73_group_node__ code
-- marker (a sentinel no real body carries - cleared by step 3), the re-parent and
-- marker-clear rewrites converge (same values re-assigned), and the drops ride
-- IF EXISTS. Flyway applies the file in ONE transaction, so no partially-merged
-- state can persist. Fresh installs converge (V29 create → V53 seed → V73 merge).
-- House DDL rules honored: COMMENT LINES CARRY NO SEMICOLONS (the V36 lesson).

INSERT INTO system.exam_body (modality, group_id, up_id, name, sort, enable, code)
SELECT g.modality, g.id, NULL, g.name, g.sort, g.enable, '__v73_group_node__'
FROM system.exam_body_group g
WHERE g.deleted = 0
  AND g.name NOT LIKE 'ut组\_%'
  AND NOT EXISTS (SELECT 1 FROM system.exam_body b
                  WHERE b.group_id = g.id AND b.code = '__v73_group_node__');

UPDATE system.exam_body b
SET up_id = n.id
FROM system.exam_body_group g
JOIN system.exam_body n ON n.group_id = g.id AND n.code = '__v73_group_node__'
WHERE b.group_id = g.id
  AND b.id <> n.id;

UPDATE system.exam_body SET code = NULL WHERE code = '__v73_group_node__';

ALTER TABLE system.exam_body DROP COLUMN IF EXISTS group_id;

DROP TABLE IF EXISTS system.exam_body_group;
