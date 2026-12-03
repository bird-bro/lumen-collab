package org.birdbro.lumen.feign.system;

import java.util.List;

import org.birdbro.common.core.R;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The setting exam-item catalog INTERNAL Feign contract (us-order-type-body-projection
 * task 2.1; design D4): the machine-facing exam-items read the US station consumes for
 * the order page's 检查类型/检查部位 projection (the order rows' item ids resolved to
 * the catalog display columns). The provider is lumen-system's internal setting family
 * {@code /api/v1/setting/internal/exam-items/**} — X-Internal-Key guarded (the
 * internal-users family precedent; the console exam-item endpoints stay JWT + perm
 * gated and are NOT this contract). The client REUSES the existing
 * {@code lumen.feign.system.url} target key (the room/number/user family — no new
 * config family) and the consumer's context-wide {@code X-Internal-Key} request
 * interceptor; registered additively on the same scan surface as
 * {@code SystemUserApi} (no config edit).
 *
 * <p>Degradation semantics: the read degrades to the HONEST EMPTY list (a display
 * projection is optional-for-correctness — the row's item ids stay the truth and the
 * frontend renders the em dash), never a fabricated column.</p>
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-exam-items", url = "${lumen.feign.system.url:}",
        fallback = SettingExamItemApiFallback.class)
public interface SettingExamItemApi {

    /**
     * Resolves the given item ids to their slim catalog projection as the
     * {@code {id, modality, bodyName}} rows (missing/deleted ids are OMITTED — the
     * omission IS the degrade; a dangling body binding degrades to a null bodyName,
     * never a failed page).
     *
     * @param ids the exam-item ids to resolve (the page's distinct itemId set)
     * @return the envelope carrying {@code data} = the slim catalog rows
     */
    @GetMapping("/api/v1/setting/internal/exam-items/list")
    R<List<ExamItemInternalSummary>> listInternalByIds(@RequestParam("ids") List<Integer> ids);
}
