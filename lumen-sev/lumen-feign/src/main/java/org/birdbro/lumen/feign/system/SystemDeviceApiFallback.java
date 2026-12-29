package org.birdbro.lumen.feign.system;

import java.util.List;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;

import org.springframework.stereotype.Component;

/**
 * Fail-closed fallback: an unverifiable 镜号 must not be accepted.
 *
 * @author birdbro
 */
@Component
public class SystemDeviceApiFallback implements SystemDeviceApi {

    @Override
    public R<DeviceInternalDetail> getInternalDevice(Integer id) {
        throw new BusinessException(ExceptionEnum.ERROR_C0001,
                "设备服务不可达，镜号校验失败（fail-fast，绝不造设备）: " + id);
    }

    @Override
    public R<List<DeviceInternalDetail>> listInternalEndo() {
        throw new BusinessException(ExceptionEnum.ERROR_C0001,
                "设备服务不可达，镜号选项读取失败（fail-fast，绝不造设备）");
    }
}
