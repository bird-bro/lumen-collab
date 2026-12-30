package org.birdbro.lumen.feign.system;

import java.util.Map;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.springframework.stereotype.Component;

/**
 * The FAIL-FAST fallback of the partition strategy contract (report-partition-sev task
 * 3.1): a fallback that guesses a partition is FORBIDDEN — silently merging or
 * splitting real exams is worse than refusing the registration, so the fallback
 * THROWS the C-class service-unreachable business exception and the registration
 * rolls back (the {@code NumberApiFallback} precedent; spec: the port failure fails
 * the registration, never a fallback partition).
 *
 * @author birdbro
 */
@Component
public class SettingPartitionStrategyApiFallback implements SettingPartitionStrategyApi {

    @Override
    public R<Map<String, String>> strategyMap() {
        throw new BusinessException(ExceptionEnum.ERROR_C0001,
                "报告划分策略服务不可达，登记拒绝（fail-fast，绝不猜测划分）");
    }
}
