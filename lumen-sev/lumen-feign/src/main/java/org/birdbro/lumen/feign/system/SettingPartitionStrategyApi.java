package org.birdbro.lumen.feign.system;

import java.util.Map;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.springframework.stereotype.Component;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The setting report-partition strategy INTERNAL Feign contract (report-partition-sev
 * task 3.1; coordination doc 2026-12-30): the machine-facing modality→strategy map the
 * department services' registration transactions resolve the report partition through.
 * The provider is lumen-system's internal setting family
 * {@code /api/v1/setting/internal/partition-strategies} — X-Internal-Key guarded (the
 * exam-items family precedent). The client REUSES the existing
 * {@code lumen.feign.system.url} target key and the consumer's context-wide
 * {@code X-Internal-Key} request interceptor; registered additively on the same scan
 * surface as {@code SettingExamItemApi} (no config edit).
 *
 * <p>Degradation semantics: NONE — the strategy is a registration-input fact, not a
 * display projection. The fail-fast fallback THROWS (the {@code NumberApiFallback}
 * precedent): a guessed partition would silently merge or split real exams, so an
 * unreachable strategy read refuses the registration (spec: the port failure fails
 * the registration, never a fallback partition).</p>
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-partition-strategies",
        url = "${lumen.feign.system.url:}",
        fallback = SettingPartitionStrategyApiFallback.class)
public interface SettingPartitionStrategyApi {

    /**
     * Reads the full modality→strategy map of every configured row (rows exist for
     * MERGE modalities only — a modality absent from the map resolves to SPLIT_ALL
     * consumer-side, the no-configuration default).
     *
     * @return the envelope carrying {@code data} = the modality→strategy map
     */
    @GetMapping("/api/v1/setting/internal/partition-strategies")
    R<Map<String, String>> strategyMap();
}
