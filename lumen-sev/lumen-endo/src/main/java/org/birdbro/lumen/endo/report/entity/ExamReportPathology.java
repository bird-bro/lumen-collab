package org.birdbro.lumen.endo.report.entity;

import java.util.Date;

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
 * The ENDO-specific 1:1 pathology/infection record for one report row.
 *
 * @author birdbro
 */
@TableName("exam_report_pathology")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class ExamReportPathology extends EntityBase {

    /** Primary key, database auto-increment. */
    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;

    /** The owning report row id (logical reference, no physical FK). */
    private Integer reportId;

    /** 病理号 (backfill-section). */
    private String pathologyNo;

    /** 活检部位 (diagnosis window). */
    private String biopsySite;

    /** 病理所见 (backfill-section). */
    private String pathoFinding;

    /** 病理诊断 (backfill-section). */
    private String pathoImpression;

    /** HP token: NEGATIVE/POSITIVE/NOT_TESTED. */
    private String hp;

    /** 乙肝表面抗原 token. */
    private String hbsag;

    /** 丙肝抗体 token. */
    private String hcvAb;

    /** 艾滋抗体 token. */
    private String hivAb;

    /** 梅毒抗体 token. */
    private String tpAb;

    /** The latest backfill operator uid. */
    private Integer backfillBy;

    /** The latest backfill moment. */
    private Date backfillAt;
}
