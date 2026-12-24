package org.birdbro.lumen.feign.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL exam-item row on the Feign wire (us-order-type-body-projection task
 * 2.1; design D3): the slim {@code {id, modality, bodyName}} projection the setting
 * exam-item catalog serves - the provider side is lumen-system's
 * {@code /api/v1/setting/internal/exam-items/list} (the
 * {@code InternalExamItemController} family, the internal-users precedent). The
 * modality rides as the RAW dict-1024 token; {@code bodyName} is the
 * SERVER-RESOLVED {@code exam_body.name} (a dangling binding degrades to null).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ExamItemInternalSummary {

    /** Item id - the order row's exam-item anchor. */
    private Integer id;

    /** 检查类型 (dict 1024 value; the raw token, rendered verbatim). */
    private String modality;

    /** 检查部位名称 (joined from exam_body; a dangling binding → null). */
    private String bodyName;
}
