package org.birdbro.lumen.core.report.dto;

import java.util.Date;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.core.report.entity.ReportContent;


/**
 * The report instance's HTTP face (us-report-workflow-sev batch 2, task 2.6): the
 * enter/submit/abandon responses carry ONE instance view - the jsonb content document
 * (the typed {@link ReportContent} face, {@code null} keys omitted by its own
 * serialization face), the mirrored status token, the lock pair (owner uid +
 * acquisition moment - the writing surface's lock badge, ruling #13), the sign pair
 * (报告医师/诊断时间), the pasted-image list (numberNo ASCENDING - ruling #5, the paper
 * strip and the side panel's one data source) and the staging-pool list. Scalar fields
 * copy the kernel {@code ReportInstance} entity 1:1 through
 * {@code BeanUtil.copyProperties(src, dest, true)} (same names - the house idiom); the
 * two child lists assemble explicitly.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReportInstanceView {

    /** The instance row id (stable across abandon/re-enter - the row survives). */
    private Integer id;

    /** The owning order id. */
    private Integer orderId;

    /** The mirrored kernel token (REGISTERED/IN_EXAM/IN_DIAGNOSIS/COMPLETED/PRINTED). */
    private String status;

    /** The full content document (sections/measures/normals/values + prose homes). */
    private ReportContent content;

    /** The enter-lock owner uid (NULL = free - abandon clears it). */
    private Integer lockOwnerUid;

    /** The lock acquisition moment (the identity a lock-conflict refusal carries). */
    private Date lockAt;

    /** 报告医师 uid (submit = sign, 提交即签). */
    private Integer signedBy;

    /** 诊断时间 (the submit moment). */
    private Date signedAt;

    /** 记录医生 uid (NULL = no explicit pick before submit). */
    private Integer recordBy;

    /** 记录医生 display name (backend-resolved; a directory outage answers null). */
    private String recordByName;

    /** 报告医师 display name (backend-resolved; a directory outage answers null). */
    private String signedByName;

    /** The applied writing-template id (the print-resolution chain's input; null =
     *  free-written - the print resolution falls to the default template). */
    private Integer repTempId;

    /** The composited body-map snapshot url (null = no sketch). */
    private String sketchUrl;

    /** The selected 镜号 device id. */
    private Integer scopeDeviceId;

    /** The 镜号 display snapshot. */
    private String scopeDeviceText;

    /** The pasted-image list, numberNo ascending (the print layout's sequence). */
    private List<ReportImageItem> images;

    /** The live critical-value event (null = none reported). */
    private ReportCriticalValueView criticalValue;

    /** The capture staging pool (免锁旁路 - survives abandon). */
    private List<CaptureFileItem> captures;
}
