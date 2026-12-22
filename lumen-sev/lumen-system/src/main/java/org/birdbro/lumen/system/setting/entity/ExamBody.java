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
 * ExamBody ({@code exam_body}, exam-setting-api): a 检查部位 - the ONE dictionary node
 * type since body-tree-unify (2026-12-22): {@code up_id} is the SOLE hierarchy and
 * former group rows are ordinary top-level nodes (V73 merge). Convention references
 * only - zero physical FKs, service-enforced (the parent must exist, stay live, and
 * belong to the same modality).
 *
 * @author birdbro
 */
@TableName("exam_body")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ExamBody extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** 检查类型 (dict 1024 value). */
    private String modality;

    /** 上级部位 (exam_body.id, nullable - NULL = a top-level node). */
    private Integer upId;

    /** 部位名称. */
    private String name;

    /** 部位编码 (optional label). */
    private String code;

    /**
     * 部位token (varchar 32, optional) - the DICOM Body Part Examined defined term
     * (CHEST / ABDOMEN / LSPINE ...), the device-recognized term the MWL composer
     * sends verbatim (exam-catalog-device-fields; the admin UI is the gatekeeper -
     * no DB constraint, the same leniency as {@code code}). V54 renamed it from
     * {@code device_token} ("token" read as an auth token) and dropped the Latin
     * {@code device_name} column (no MWL consumer).
     */
    private String deviceBodyPart;
    /** 排序. */
    private Integer sort;

    /** 启用 (dict 1000 common_status codes). */
    private Integer enable;

    /** 备注 (optional note, V35). */
    private String remark;
}
