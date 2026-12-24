package org.birdbro.lumen.us.report.service.support;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.lumen.core.report.entity.ReportImage;
import org.birdbro.lumen.core.report.mapper.ReportImageMapper;

/**
 * The paste-set numbering mechanics (us-report-workflow-sev batch 3, design decision
 * 5: numberNo 批量重排 1..N 无洞 - the sequence drives the future print layout, user
 * ruling #5). Stateless collaborator living in {@code service/support/} per the
 * service-package layout rule; every mutation runs on the CALLER's transaction (the
 * row lock serialization rides the caller's {@code selectOrderIdForUpdate}).
 *
 * @author birdbro
 */
public final class UsReportImageNumbering {

    private UsReportImageNumbering() {
    }

    /**
     * Renumbers the report's LIVE image set 1..N without gaps (numberNo ascending,
     * row id as the tiebreak), writing only the rows whose number actually changes -
     * the 补洞 write-back behind unpin and the staging-file cascade. The entity-CRUD
     * update route keeps the audit fills (update_by/update_time ride the operator's
     * request).
     */
    public static void renumberCompacted(ReportImageMapper mapper, Integer reportId) {
        List<ReportImage> live = mapper.selectList(new LambdaQueryWrapper<ReportImage>()
                .eq(ReportImage::getReportId, reportId)
                .orderByAsc(ReportImage::getNumberNo)
                .orderByAsc(ReportImage::getId));
        int no = 1;
        for (ReportImage image : live) {
            if (!Integer.valueOf(no).equals(image.getNumberNo())) {
                ReportImage patch = new ReportImage();
                patch.setId(image.getId());
                patch.setNumberNo(no);
                mapper.updateById(patch);
            }
            no++;
        }
    }

    /**
     * The next append number for a paste: max(live numberNo) + 1, 1 on an empty set -
     * robust against legacy holes (never assumes a compacted set).
     */
    public static int nextNumberNo(ReportImageMapper mapper, Integer reportId) {
        List<ReportImage> head = mapper.selectList(new LambdaQueryWrapper<ReportImage>()
                .eq(ReportImage::getReportId, reportId)
                .orderByDesc(ReportImage::getNumberNo)
                .last("LIMIT 1"));
        return head.isEmpty() ? 1 : head.get(0).getNumberNo() + 1;
    }
}
