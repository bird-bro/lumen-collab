package org.birdbro.lumen.core.report.service;

import javax.validation.Valid;

import org.birdbro.lumen.core.report.dto.ReportCriticalValueRequest;
import org.birdbro.lumen.core.report.dto.ReportInstanceView;

/**
 * The US report critical-value closed loop (us-report-critical-value-sev): reporting
 * persists one live event; confirmation closes it. Both actions return the same instance
 * face the lifecycle actions use so the page patches from one source of truth.
 *
 * @author birdbro
 */
public interface ReportCriticalValueService {

    /** Reports or replaces a live REPORTED event. */
    ReportInstanceView report(Integer orderId, @Valid ReportCriticalValueRequest request);

    /** Confirms the live REPORTED event. */
    ReportInstanceView confirm(Integer orderId);

    /** Revokes the live REPORTED/CONFIRMED event into CANCELLED. */
    ReportInstanceView cancel(Integer orderId);
}
