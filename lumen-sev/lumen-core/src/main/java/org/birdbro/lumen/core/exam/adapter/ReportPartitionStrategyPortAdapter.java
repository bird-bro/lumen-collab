package org.birdbro.lumen.core.exam.adapter;

import java.util.Map;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.core.exam.ReportPartitionStrategyPort;
import org.birdbro.lumen.feign.system.SettingPartitionStrategyApi;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * The kernel {@link ReportPartitionStrategyPort} adapter (report-partition-sev task
 * 3.1 - MIRRORS the {@code NumberIssuerPortAdapter} precedent): delegates to the
 * setting-domain internal strategy map Feign contract (X-Internal-Key guarded -
 * {@code FeignInternalKeyConfig} carries the header; direct url
 * {@code lumen.feign.system.url}). Absence from the map IS the split default (the
 * table holds merge rows only) — the adapter answers SPLIT_ALL for a blank scope or a
 * missing key, and anything other than a verbatim MERGE_ALL token reads as split (the
 * server CHECK constrains the set; the adapter never trusts a third value).
 *
 * <p>Fail-closed contract (the port's own): a missing envelope/data refuses B0001,
 * and a transport failure propagates UNTOUCHED (the fail-fast fallback throws C0001) —
 * a fallback that guesses a partition is FORBIDDEN, the registration refuses instead.</p>
 *
 * @author birdbro
 */
@Component
public class ReportPartitionStrategyPortAdapter implements ReportPartitionStrategyPort {

    private static final String MERGE_ALL = "MERGE_ALL";
    private static final String SPLIT_ALL = "SPLIT_ALL";

    private final SettingPartitionStrategyApi api;

    public ReportPartitionStrategyPortAdapter(SettingPartitionStrategyApi api) {
        this.api = api;
    }

    @Override
    public String resolveStrategy(String modality) {
        R<Map<String, String>> envelope = api.strategyMap();
        if (envelope == null || envelope.getData() == null) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "报告划分策略响应缺失数据（fail-closed，绝不猜测划分）");
        }
        if (!StringUtils.hasText(modality)) {
            return SPLIT_ALL;
        }
        String strategy = envelope.getData().get(modality);
        return MERGE_ALL.equals(strategy) ? MERGE_ALL : SPLIT_ALL;
    }
}
