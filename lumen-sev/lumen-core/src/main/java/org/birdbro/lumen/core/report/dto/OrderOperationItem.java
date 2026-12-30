package org.birdbro.lumen.core.report.dto;

import java.util.Date;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.birdbro.lumen.core.exam.entity.OperationFieldChange;

/**
 * One operation-log row on the order timeline (user ruling 2026-12-08 - the
 * 操作记录 modal's read shape; the log rides {@code us_order_operation_log}). The
 * operator display name resolves through the system user directory at read time -
 * an unresolvable uid answers null (the UI renders blank, never a guess).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OrderOperationItem {

    /** The log row id (the stable ordering anchor on equal timestamps). */
    private Integer id;

    /** The action token (REGISTER/AMEND/CANCEL/ENTER/REOPEN/SAVE_DRAFT/SUBMIT/ABANDON/PASTE/UNPIN/REORDER/CAPTURE/DELETE_CAPTURE/PATHOLOGY_BACKFILL). */
    private String action;

    /** The free-form detail (the recall's previous status, the capture file name, ...). */
    private String detail;

    /** Structured before/after field diffs (null for actions without field diffs or legacy rows). */
    private List<OperationFieldChange> changes;

    /** The operator's display name (null when the directory read degrades). */
    private String operatorName;

    /** The operation wall-clock moment. */
    private Date operateTime;
}
