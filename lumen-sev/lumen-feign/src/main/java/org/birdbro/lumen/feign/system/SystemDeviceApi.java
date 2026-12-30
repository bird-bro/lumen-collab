package org.birdbro.lumen.feign.system;

import java.util.List;

import org.birdbro.common.core.R;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * The INTERNAL org-device contract for the ENDO report 镜号 validation. The provider
 * is X-Internal-Key guarded; a missing or deleted device answers data null.
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-devices", url = "${lumen.feign.system.url:}",
        fallback = SystemDeviceApiFallback.class)
public interface SystemDeviceApi {

    /**
     * Reads one device's ENDO-type validation fields.
     *
     * @param id the device id
     * @return the device projection, or null data when absent
     */
    @GetMapping("/api/v1/system/internal/org-devices/{id}")
    R<DeviceInternalDetail> getInternalDevice(@PathVariable("id") Integer id);

    /**
     * Lists the live ENDO-type devices as the report 镜号 options feed.
     *
     * @return the envelope carrying slim device rows ordered by id
     */
    @GetMapping("/api/v1/system/internal/org-devices/list")
    R<List<DeviceInternalDetail>> listInternalEndo();
}
