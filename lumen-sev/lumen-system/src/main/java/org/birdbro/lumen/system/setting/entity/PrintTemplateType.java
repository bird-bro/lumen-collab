package org.birdbro.lumen.system.setting.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import org.birdbro.common.core.base.EntityBase;

/**
 * PrintTemplateType ({@code rep_print_template_type}, report-print-template batch 1
 * - spec delta exam-setting "Print Template Columns"): ONE exam-type binding - the
 * anchor is a rep_temp DIRECTORY row (flag=0, the 腹部/心脏/… categories the writing
 * side organizes by; design D4). {@code type_id} is UNIQUE among LIVE rows
 * (partial unique backstop) - one print template per exam type; a template's
 * binding set is written FULL-REPLACE (the RoleService binding family precedent).
 * Template-side soft delete unbinds (soft-deletes the binding rows).
 *
 * @author birdbro
 */
@TableName("rep_print_template_type")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class PrintTemplateType extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The bound print template (rep_print_template.id). */
    private Integer templateId;

    /** The exam-type anchor (rep_temp.id of a DIRECTORY row, flag=0). */
    private Integer typeId;
}
