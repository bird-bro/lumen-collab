package org.birdbro.lumen.core.report.service.impl;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Set;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import org.birdbro.common.core.R;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.FileUtils;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.mapper.CaptureFileMapper;
import org.birdbro.lumen.core.report.mapper.ReportCriticalValueMapper;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;
import org.birdbro.lumen.core.report.dto.ReportScopeDeviceResult;
import org.birdbro.lumen.core.report.dto.ReportSketchSnapshotResult;
import org.birdbro.lumen.core.report.service.ReportSpecialContentService;
import org.birdbro.lumen.core.report.service.support.ReportRefusals;
import org.birdbro.lumen.core.report.service.support.ReportViews;
import org.birdbro.lumen.feign.system.DeviceInternalDetail;
import org.birdbro.lumen.feign.system.SystemDeviceApi;
import org.birdbro.lumen.feign.system.SystemUserApi;

/**
 * Implements the stage-D sketch and 镜号 seams. The serialization row lock precedes
 * the ownership/status guard, matching the report-write discipline.
 *
 * @author birdbro
 */
@Service
public class ReportSpecialContentServiceImpl implements ReportSpecialContentService {

    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("png", "jpg", "jpeg", "webp");

    private final ReportInstanceMapper reportInstanceMapper;
    private final CaptureFileMapper captureFileMapper;
    private final SystemDeviceApi systemDeviceApi;

    @Value("${upload.home}")
    private String uploadHome;

    @Value("${upload.capture}")
    private String uploadCapture;

    private final SystemUserApi systemUserApi;
    private final ReportCriticalValueMapper criticalValueMapper;

    public ReportSpecialContentServiceImpl(ReportInstanceMapper reportInstanceMapper,
            CaptureFileMapper captureFileMapper, SystemDeviceApi systemDeviceApi,
            SystemUserApi systemUserApi, ReportCriticalValueMapper criticalValueMapper) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.captureFileMapper = captureFileMapper;
        this.systemDeviceApi = systemDeviceApi;
        this.systemUserApi = systemUserApi;
        this.criticalValueMapper = criticalValueMapper;
    }

    @Override
    @Transactional
    public ReportSketchSnapshotResult uploadSketch(Integer orderId, MultipartFile file) {
        Integer operatorUid = SecurityUtils.getUserId();
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        ReportInstance instance = requireOwnerInDiagnosis(orderId, operatorUid, "示意图快照");
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "示意图快照不能为空");
        }
        String extension = FileUtil.extName(file.getOriginalFilename());
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "仅支持 png/jpg/jpeg/webp 示意图快照");
        }
        String url;
        try {
            url = FileUtils.uploadFile(file, uploadCapture + java.io.File.separator
                    + new SimpleDateFormat("yyyy/MM/dd").format(new Date()), uploadHome);
        } catch (IOException e) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "上传示意图快照失败: " + e.getMessage(), e);
        }
        if (StrUtil.isBlank(url)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "示意图快照不能为空");
        }
        patchInstance(instance.getId(), new LambdaUpdateWrapper<ReportInstance>()
                .eq(ReportInstance::getId, instance.getId())
                .set(ReportInstance::getSketchUrl, url));
        return ReportSketchSnapshotResult.builder().url(url).build();
    }

    @Override
    @Transactional
    public ReportScopeDeviceResult setScopeDevice(Integer orderId, Integer deviceId) {
        Integer operatorUid = SecurityUtils.getUserId();
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        ReportInstance instance = requireOwnerInDiagnosis(orderId, operatorUid, "设置镜号");
        String text = null;
        if (deviceId != null) {
            DeviceInternalDetail device = readDevice(deviceId);
            if (device == null || !"ENDO".equals(device.getType())) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "镜号必须是 ENDO 类型设备: " + deviceId);
            }
            text = device.getName() + "（" + StrUtil.nullToEmpty(device.getModel()) + "）";
        }
        Integer storedId = deviceId;
        patchInstance(instance.getId(), new LambdaUpdateWrapper<ReportInstance>()
                .eq(ReportInstance::getId, instance.getId())
                .set(ReportInstance::getScopeDeviceId, storedId)
                .set(ReportInstance::getScopeDeviceText, text));
        return ReportScopeDeviceResult.builder()
                .scopeDeviceId(storedId)
                .scopeDeviceText(text)
                .build();
    }

    private DeviceInternalDetail readDevice(Integer deviceId) {
        R<DeviceInternalDetail> answer = systemDeviceApi.getInternalDevice(deviceId);
        return answer == null ? null : answer.getData();
    }

    private void patchInstance(Integer id, LambdaUpdateWrapper<ReportInstance> wrapper) {
        reportInstanceMapper.update(null, wrapper);
    }

    private ReportInstance requireOwnerInDiagnosis(Integer orderId, Integer operatorUid,
            String action) {
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getOrderId, orderId));
        if (instance == null) {
            throw ReportRefusals.missingInstance(orderId);
        }
        boolean ownerInDiagnosis = operatorUid.equals(instance.getLockOwnerUid())
                && ExamOrderStatus.IN_DIAGNOSIS.name().equals(instance.getStatus());
        if (!ownerInDiagnosis) {
            throw ReportRefusals.conflict(instance, operatorUid, action);
        }
        return instance;
    }
}
