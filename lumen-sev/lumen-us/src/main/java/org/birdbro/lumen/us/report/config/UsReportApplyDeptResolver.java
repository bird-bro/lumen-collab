package org.birdbro.lumen.us.report.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.lumen.core.report.service.ReportApplyDeptResolver;
import org.birdbro.lumen.us.station.entity.UsRegistrationExt;
import org.birdbro.lumen.us.station.mapper.UsRegistrationExtMapper;
import org.springframework.stereotype.Component;

/**
 * Supplies the US registration extension's 申请科室 to the shared print view.
 *
 * @author birdbro
 */
@Component
public class UsReportApplyDeptResolver implements ReportApplyDeptResolver {

    private final UsRegistrationExtMapper registrationExtMapper;

    public UsReportApplyDeptResolver(UsRegistrationExtMapper registrationExtMapper) {
        this.registrationExtMapper = registrationExtMapper;
    }

    @Override
    public String applyDept(Integer orderId) {
        try {
            UsRegistrationExt ext = registrationExtMapper.selectOne(
                    new LambdaQueryWrapper<UsRegistrationExt>()
                            .eq(UsRegistrationExt::getOrderId, orderId)
                            .last("LIMIT 1"));
            return ext == null ? null : ext.getApplyDept();
        } catch (Exception degraded) {
            return null;
        }
    }
}
