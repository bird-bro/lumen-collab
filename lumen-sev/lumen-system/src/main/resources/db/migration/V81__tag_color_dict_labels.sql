-- V81__tag_color_dict_labels.sql - backfill the tagColor Chinese display labels.
--
-- The V9 model carries optional display metadata in tag (the 1031 color-token
-- precedent). The values remain the stable palette tokens; tag is the web aria
-- label. The IS DISTINCT FROM guard makes a replay an UPDATE-count no-op.

UPDATE public.dict_detail
SET tag = CASE value
    WHEN 'BLUE'  THEN '蓝'
    WHEN 'GREEN' THEN '绿'
    WHEN 'AMBER' THEN '琥珀'
    WHEN 'CYAN'  THEN '青'
    WHEN 'PURPLE' THEN '紫'
    WHEN 'GOLD'  THEN '金'
END
WHERE ca_id = 1038
  AND deleted = 0
  AND value IN ('BLUE', 'GREEN', 'AMBER', 'CYAN', 'PURPLE', 'GOLD')
  AND tag IS DISTINCT FROM CASE value
    WHEN 'BLUE'  THEN '蓝'
    WHEN 'GREEN' THEN '绿'
    WHEN 'AMBER' THEN '琥珀'
    WHEN 'CYAN'  THEN '青'
    WHEN 'PURPLE' THEN '紫'
    WHEN 'GOLD'  THEN '金'
END;
