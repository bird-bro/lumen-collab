package org.birdbro.lumen.system.setting.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL exam-item row (us-order-type-body-projection task 1.1; design D3): the
 * slim {@code {id, modality, bodyName}} projection the exam-item catalog serves to
 * service-to-service consumers — the wire shape the {@code SettingExamItemApi} Feign
 * clients read (the {@code UserInternalSummary} provider-side precedent; NEVER the
 * full entity). The modality rides as the RAW dict-1024 token (no dict join anywhere);
 * {@code bodyName} is the SERVER-RESOLVED {@code exam_body.name} (the D2 display-
 * resolution spirit — a dangling body binding degrades to null, never a failure).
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
