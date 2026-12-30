package org.birdbro.lumen.feign.system;

import org.birdbro.common.core.R;

import org.springframework.stereotype.Component;

/**
 * The department read degrades to ABSENT data (department-code-binding): a station
 * room directory then returns an empty list and create-time room validation refuses.
 * A fabricated department would break the fail-closed contract.
 *
 * @author birdbro
 */
@Component
public class SystemDepartmentApiFallback implements SystemDepartmentApi {

    @Override
    public R<DepartmentInternalDto> getInternalByCode(String code) {
        return R.ofSuccess(null);
    }
}
