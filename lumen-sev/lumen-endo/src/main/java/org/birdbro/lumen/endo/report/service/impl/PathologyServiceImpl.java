package org.birdbro.lumen.endo.report.service.impl;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;

import org.birdbro.lumen.core.exam.entity.ExamOrderStatus;
import org.birdbro.lumen.core.exam.entity.OperationFieldChange;
import org.birdbro.lumen.core.exam.entity.OrderOperationLog;
import org.birdbro.lumen.core.exam.mapper.OrderOperationLogMapper;
import org.birdbro.lumen.core.report.entity.ReportInstance;
import org.birdbro.lumen.core.report.entity.ReportPdfVersion;
import org.birdbro.lumen.core.report.mapper.ReportInstanceMapper;
import org.birdbro.lumen.core.report.service.ReportPdfArchiveService;
import org.birdbro.lumen.core.report.service.support.ReportRefusals;
import org.birdbro.lumen.endo.report.dto.PathologyBackfillRequest;
import org.birdbro.lumen.endo.report.dto.PathologyFace;
import org.birdbro.lumen.endo.report.dto.PathologySaveRequest;
import org.birdbro.lumen.endo.report.entity.ExamReportPathology;
import org.birdbro.lumen.endo.report.mapper.DictResultMapper;
import org.birdbro.lumen.endo.report.mapper.ExamReportPathologyMapper;
import org.birdbro.lumen.endo.report.service.PathologyService;

/**
 * Implements the lazy 1:1 pathology face and the two edit envelopes. The backfill
 * transaction commits the record, PATHOLOGY_BACKFILL row and PENDING version row
 * together; the archive worker runs after commit and never rolls it back.
 *
 * @author birdbro
 */
@Service
public class PathologyServiceImpl implements PathologyService {

    private static final int HP_RESULT_DICT_ID = 1037;
    private static final int SCREEN_RESULT_DICT_ID = 1036;

    private final ReportInstanceMapper reportInstanceMapper;
    private final ExamReportPathologyMapper pathologyMapper;
    private final OrderOperationLogMapper operationLogMapper;
    private final ReportPdfArchiveService pdfArchiveService;
    private final DictResultMapper dictResultMapper;

    public PathologyServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ExamReportPathologyMapper pathologyMapper,
            OrderOperationLogMapper operationLogMapper,
            ReportPdfArchiveService pdfArchiveService) {
        this(reportInstanceMapper, pathologyMapper, operationLogMapper, pdfArchiveService, null);
    }

    @Autowired
    public PathologyServiceImpl(ReportInstanceMapper reportInstanceMapper,
            ExamReportPathologyMapper pathologyMapper,
            OrderOperationLogMapper operationLogMapper,
            ReportPdfArchiveService pdfArchiveService,
            DictResultMapper dictResultMapper) {
        this.reportInstanceMapper = reportInstanceMapper;
        this.pathologyMapper = pathologyMapper;
        this.operationLogMapper = operationLogMapper;
        this.pdfArchiveService = pdfArchiveService;
        this.dictResultMapper = dictResultMapper;
    }

    @Override
    public PathologyFace read(Integer orderId) {
        ReportInstance instance = requireInstance(orderId);
        ExamReportPathology record = findRecord(instance.getId());
        return record == null ? PathologyFace.builder().build() : toFace(record);
    }

    @Override
    @Transactional
    public PathologyFace save(Integer orderId, PathologySaveRequest request) {
        Integer operatorUid = SecurityUtils.getUserId();
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        ReportInstance instance = requireOwnerInDiagnosis(orderId, operatorUid, "保存病理信息");
        validateTokens(request);
        ExamReportPathology record = findRecord(instance.getId());
        List<OperationFieldChange> changes = new ArrayList<>();
        if (record == null) {
            record = ExamReportPathology.builder().reportId(instance.getId()).build();
            applyDiagnosisFields(record, request);
            pathologyMapper.insert(record);
        }
        else {
            collectChanges(changes, "病理号", record.getPathologyNo(), request.getPathologyNo());
            collectChanges(changes, "活检部位", record.getBiopsySite(), request.getBiopsySite());
            collectChanges(changes, "病理所见", record.getPathoFinding(), request.getPathoFinding());
            collectChanges(changes, "病理诊断", record.getPathoImpression(), request.getPathoImpression());
            collectChanges(changes, "HP", record.getHp(), request.getHp());
            collectChanges(changes, "乙肝表面抗原", record.getHbsag(), request.getHbsag());
            collectChanges(changes, "丙肝抗体", record.getHcvAb(), request.getHcvAb());
            collectChanges(changes, "艾滋抗体", record.getHivAb(), request.getHivAb());
            collectChanges(changes, "梅毒抗体", record.getTpAb(), request.getTpAb());
            applyDiagnosisFields(record, request);
            pathologyMapper.updateById(record);
        }
        operationLogMapper.insert(OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(instance.getId())
                .action("SAVE_DRAFT")
                .detail("保存病理信息")
                .changes(changes.isEmpty() ? null : changes)
                .operateTime(new Date())
                .build());
        return toFace(record);
    }

    @Override
    @Transactional
    public PathologyFace backfill(Integer orderId, PathologyBackfillRequest request) {
        Integer operatorUid = SecurityUtils.getUserId();
        reportInstanceMapper.selectOrderIdForUpdate(orderId);
        ReportInstance instance = requireSignedInstance(orderId, "病理回填");
        ExamReportPathology record = findRecord(instance.getId());
        List<OperationFieldChange> changes = new ArrayList<>();
        if (record == null) {
            record = ExamReportPathology.builder().reportId(instance.getId()).build();
        }
        collectChanges(changes, "病理号", record.getPathologyNo(), request.getPathologyNo());
        collectChanges(changes, "病理所见", record.getPathoFinding(), request.getPathoFinding());
        collectChanges(changes, "病理诊断", record.getPathoImpression(), request.getPathoImpression());
        record.setPathologyNo(request.getPathologyNo());
        record.setPathoFinding(request.getPathoFinding());
        record.setPathoImpression(request.getPathoImpression());
        record.setBackfillBy(operatorUid);
        record.setBackfillAt(new Date());
        if (record.getId() == null) {
            pathologyMapper.insert(record);
        }
        else {
            pathologyMapper.updateById(record);
        }
        operationLogMapper.insert(OrderOperationLog.builder()
                .orderId(orderId)
                .reportId(instance.getId())
                .action("PATHOLOGY_BACKFILL")
                .detail(StrUtil.blankToDefault(request.getPathologyNo(), "病理回填"))
                .changes(changes.isEmpty() ? null : changes)
                .operateTime(new Date())
                .build());
        Integer versionId = pdfArchiveService.appendVersion(orderId,
                ReportPdfVersion.TRIGGER_PATHOLOGY_BACKFILL, operatorUid);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    pdfArchiveService.archiveAsync(orderId, versionId);
                }
            });
        }
        return toFace(record);
    }

    private void applyDiagnosisFields(ExamReportPathology record, PathologySaveRequest request) {
        record.setPathologyNo(request.getPathologyNo());
        record.setBiopsySite(request.getBiopsySite());
        record.setPathoFinding(request.getPathoFinding());
        record.setPathoImpression(request.getPathoImpression());
        record.setHp(request.getHp());
        record.setHbsag(request.getHbsag());
        record.setHcvAb(request.getHcvAb());
        record.setHivAb(request.getHivAb());
        record.setTpAb(request.getTpAb());
    }

    private void validateTokens(PathologySaveRequest request) {
        validateToken("HP", "幽门螺杆菌定性", request.getHp(), HP_RESULT_DICT_ID);
        validateToken("乙肝表面抗原", "感染筛查定性", request.getHbsag(), SCREEN_RESULT_DICT_ID);
        validateToken("丙肝抗体", "感染筛查定性", request.getHcvAb(), SCREEN_RESULT_DICT_ID);
        validateToken("艾滋抗体", "感染筛查定性", request.getHivAb(), SCREEN_RESULT_DICT_ID);
        validateToken("梅毒抗体", "感染筛查定性", request.getTpAb(), SCREEN_RESULT_DICT_ID);
    }

    private void validateToken(String label, String dictionaryName, String token, int caId) {
        if (token != null && dictResultMapper.countLiveDictValue(caId, token) == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    label + "取值必须来自结果字典（" + dictionaryName + "）");
        }
    }

    private ReportInstance requireInstance(Integer orderId) {
        ReportInstance instance = reportInstanceMapper.selectOne(
                new LambdaQueryWrapper<ReportInstance>()
                        .eq(ReportInstance::getOrderId, orderId));
        if (instance == null) {
            throw ReportRefusals.missingInstance(orderId);
        }
        return instance;
    }

    private ReportInstance requireOwnerInDiagnosis(Integer orderId, Integer operatorUid,
            String action) {
        ReportInstance instance = requireInstance(orderId);
        boolean ownerInDiagnosis = operatorUid.equals(instance.getLockOwnerUid())
                && ExamOrderStatus.IN_DIAGNOSIS.name().equals(instance.getStatus());
        if (!ownerInDiagnosis) {
            throw ReportRefusals.conflict(instance, operatorUid, action);
        }
        return instance;
    }

    private ReportInstance requireSignedInstance(Integer orderId, String action) {
        ReportInstance instance = requireInstance(orderId);
        String status = instance.getStatus();
        boolean signed = ExamOrderStatus.COMPLETED.name().equals(status)
                || ExamOrderStatus.PRINTED.name().equals(status);
        if (!signed) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    action + "仅限已诊断/已打印报告");
        }
        return instance;
    }

    private ExamReportPathology findRecord(Integer reportId) {
        return pathologyMapper.selectOne(new LambdaQueryWrapper<ExamReportPathology>()
                .eq(ExamReportPathology::getReportId, reportId));
    }

    private PathologyFace toFace(ExamReportPathology record) {
        return PathologyFace.builder()
                .pathologyNo(record.getPathologyNo())
                .biopsySite(record.getBiopsySite())
                .pathoFinding(record.getPathoFinding())
                .pathoImpression(record.getPathoImpression())
                .hp(record.getHp())
                .hbsag(record.getHbsag())
                .hcvAb(record.getHcvAb())
                .hivAb(record.getHivAb())
                .tpAb(record.getTpAb())
                .backfillBy(record.getBackfillBy())
                .backfillAt(record.getBackfillAt())
                .build();
    }

    private void collectChanges(List<OperationFieldChange> changes, String field,
            String before, String after) {
        if (!java.util.Objects.equals(before, after)) {
            changes.add(OperationFieldChange.builder()
                    .field(field).before(before).after(after).build());
        }
    }
}
