package org.birdbro.lumen.feign.system;

import java.util.Collections;
import java.util.List;

import org.birdbro.common.core.R;

import org.springframework.stereotype.Component;

/**
 * The fallback of the setting exam-item catalog internal contract
 * (us-order-type-body-projection task 2.1; design D4): the 检查类型/检查部位
 * projection degrades to the HONEST EMPTY list — a display column is
 * optional-for-correctness (the row's item ids stay the truth; the frontend renders
 * the em dash), so the degraded page shows blank columns instead of failing (the
 * user LIST fallback's honest empty semantics; the fail-closed shape is reserved for
 * VALIDATION reads, which this is not).
 *
 * @author birdbro
 */
@Component
public class SettingExamItemApiFallback implements SettingExamItemApi {

    @Override
    public R<List<ExamItemInternalSummary>> listInternalByIds(List<Integer> ids) {
        return R.ofSuccess(Collections.emptyList());
    }
}
