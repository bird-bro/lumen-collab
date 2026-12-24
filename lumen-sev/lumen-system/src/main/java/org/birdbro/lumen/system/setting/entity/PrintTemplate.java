package org.birdbro.lumen.system.setting.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import org.birdbro.common.core.base.EntityBase;
import org.birdbro.lumen.system.setting.dto.PrintTemplateConfig;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateConfigJsonbTypeHandler;

/**
 * PrintTemplate ({@code rep_print_template}, report-print-template batch 1 - spec
 * delta exam-setting "Print Template Columns"): one department-agnostic print
 * template - the fixed skeleton's knob set rides {@code config} jsonb verbatim
 * (unknown keys preserved by the D3 normalizer contract). A row with NO modality
 * bindings IS the 通用 fallback template (print-template-unbound-fallback; no
 * explicit default flag exists).
 *
 * @author birdbro
 */
@TableName(value = "rep_print_template", autoResultMap = true)
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class PrintTemplate extends EntityBase {

    /** Primary key, database auto-increment (the seed default pins id 1). */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** Template name (the management list's display name). */
    private String name;

    /** Report title text rendered in the page header. */
    private String title;

    /** Layout knobs (jsonb; D3 fixed skeleton + structured config). */
    @TableField(typeHandler = PrintTemplateConfigJsonbTypeHandler.class)
    private PrintTemplateConfig config;

    /** Enabled switch (disabled templates stay visible in management, unmatched). */
    private Integer enable;

    /**
     * The bound exam type (dict-1024 modality VALUE token, e.g. US; V68 - user
     * ruling 2026-12-09: SINGLE-SELECT, one template serves one type; NULL = the
     * 通用 fallback). Unique among LIVE rows (partial unique index - one template
     * per modality, race-free).
     */
    private String modality;
}
