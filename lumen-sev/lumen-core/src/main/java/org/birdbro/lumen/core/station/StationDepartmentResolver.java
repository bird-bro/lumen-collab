package org.birdbro.lumen.core.station;

import java.util.Optional;

import cn.hutool.core.util.StrUtil;
import org.birdbro.lumen.feign.system.DepartmentInternalDto;
import org.birdbro.lumen.feign.system.SystemDepartmentApi;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Resolves the station's stable department code to its current department id
 * (department-code-binding). No cache is kept: a rebuilt department row is followed
 * without a service restart. Absence is represented by an empty answer so every
 * consumer keeps its existing fail-closed behavior; the legacy descriptor ID is used
 * only when no code is configured.
 *
 * @author birdbro
 */
@Component
public class StationDepartmentResolver {

    private final SystemDepartmentApi systemDepartmentApi;

    @Autowired
    public StationDepartmentResolver(SystemDepartmentApi systemDepartmentApi) {
        this.systemDepartmentApi = systemDepartmentApi;
    }

    /**
     * Resolves the descriptor binding, preferring the configured department code.
     *
     * @param descriptor the host-supplied station descriptor
     * @return the current department id, or empty when unbound/unresolvable
     */
    public Optional<Long> resolve(StationRegistrationDescriptor descriptor) {
        if (descriptor == null) {
            return Optional.empty();
        }
        String code = StrUtil.trimToNull(descriptor.getDepartmentCode());
        if (code == null) {
            return Optional.ofNullable(descriptor.getDepartmentId());
        }
        org.birdbro.common.core.R<DepartmentInternalDto> answer =
                systemDepartmentApi.getInternalByCode(code);
        DepartmentInternalDto department = answer == null ? null : answer.getData();
        if (department == null || department.getId() == null
                || department.getStatus() == null || department.getStatus() != 1) {
            return Optional.empty();
        }
        return Optional.of(department.getId().longValue());
    }
}
