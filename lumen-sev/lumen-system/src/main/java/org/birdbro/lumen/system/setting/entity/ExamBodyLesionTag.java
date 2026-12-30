package org.birdbro.lumen.system.setting.entity;

import java.math.BigDecimal;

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
 * ExamBodyLesionTag ({@code exam_body_lesion_tag}): one body-map dot definition.
 *
 * @author birdbro
 */
@TableName("exam_body_lesion_tag")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ExamBodyLesionTag extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The exam body anchor (logical reference, no physical FK). */
    private Integer bodyId;

    /** Tag display name (unique per body among live rows). */
    private String tagName;

    /** Color token: BLUE/GREEN/AMBER. */
    private String tagColor;

    /** Dot x percent (0-100). */
    private BigDecimal coordX;

    /** Dot y percent (0-100). */
    private BigDecimal coordY;

    /** Display sort. */
    private Integer sortNo;
}
