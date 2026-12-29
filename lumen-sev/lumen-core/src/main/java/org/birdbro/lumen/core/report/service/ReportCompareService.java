package org.birdbro.lumen.core.report.service;

import com.baomidou.mybatisplus.core.metadata.IPage;

import org.birdbro.lumen.core.report.dto.ReportCompareCandidate;
import org.birdbro.lumen.core.report.dto.ReportCompareCandidateQuery;
import org.birdbro.lumen.core.report.dto.ReportHistoryDetail;

/**
 * The multi-report compare reads (us-multi-report-compare-sev): a paged signed-report
 * candidate search and the picked report's lock-free detail. READ-ONLY end to end; the
 * existing history service keeps its own COMPLETED-only contract.
 *
 * @author birdbro
 */
public interface ReportCompareService {

    /**
     * Pages signed compare candidates across patients/orders.
     *
     * @param query the optional filters and page bounds
     * @return the signed candidates, newest diagnosed first
     */
    IPage<ReportCompareCandidate> search(ReportCompareCandidateQuery query);

    /**
     * Reads one signed report's compare detail.
     *
     * @param reportId the report row id
     * @return the content document and ordered paste list
     */
    ReportHistoryDetail readDetail(Integer reportId);
}
