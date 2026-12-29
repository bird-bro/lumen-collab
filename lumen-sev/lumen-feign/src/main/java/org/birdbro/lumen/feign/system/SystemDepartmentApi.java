package org.birdbro.lumen.feign.system;

import org.birdbro.common.core.R;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The system department INTERNAL Feign contract (department-code-binding): one read
 * resolves the immutable department code to its current enabled department id. The
 * provider is lumen-system's internal family
 * {@code /api/v1/system/internal/org-deps/**}; it is X-Internal-Key guarded and
 * answers no data when the code is missing, disabled, deleted, or ambiguous across
 * campuses. The station consumer fail-closes on absent data.
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-departments", url = "${lumen.feign.system.url:}",
        fallback = SystemDepartmentApiFallback.class)
public interface SystemDepartmentApi {

    /**
     * Resolves an immutable department code to the current enabled department row.
     *
     * @param code the stable department code
     * @return the envelope carrying the department row, or null data on no unique match
     */
    @GetMapping("/api/v1/system/internal/org-deps/by-code/{code}")
    R<DepartmentInternalDto> getInternalByCode(@PathVariable("code") String code);
}
