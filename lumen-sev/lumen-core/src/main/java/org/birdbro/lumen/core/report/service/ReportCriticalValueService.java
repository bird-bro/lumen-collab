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

    // ------------------------------------------------- row variants (report-partition 4.4)

    /** REPORT ROW: the per-row critical value - the event lives on the ACTIVE tab's row. */
    ReportInstanceView report(Integer orderId, Integer repId,
            ReportCriticalValueRequest request);

    /** CONFIRM ROW: the per-row confirmation. */
    ReportInstanceView confirm(Integer orderId, Integer repId);

    /** CANCEL ROW: the per-row revocation. */
    ReportInstanceView cancel(Integer orderId, Integer repId);
}
