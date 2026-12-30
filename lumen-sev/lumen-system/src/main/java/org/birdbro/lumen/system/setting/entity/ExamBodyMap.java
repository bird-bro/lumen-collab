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
 * ExamBodyMap ({@code exam_body_map}): the one live composited base-map per body.
 *
 * @author birdbro
 */
@TableName("exam_body_map")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ExamBodyMap extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The exam body anchor (logical reference, no physical FK). */
    private Integer bodyId;

    /** The uploaded base-map url (/profile/**). */
    private String imageUrl;
}
