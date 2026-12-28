package org.birdbro.lumen.core.exam.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One changed-field entry on an operation log row ({@code exam_order_operation_log.changes}).
 * Preserves untruncated before/after values for both registration amendments and report edits.
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class OperationFieldChange {

    /** User-facing field label (e.g. "影像学所见", "姓名", "主动脉根部内径"). */
    private String field;

    /** Value prior to the operation (null when previously empty). */
    private String before;

    /** Value after the operation (null when cleared/removed). */
    private String after;
}
