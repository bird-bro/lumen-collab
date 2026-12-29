package org.birdbro.lumen.core.report.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import lombok.Data;

/**
 * The multi-report compare candidate search filters (us-multi-report-compare-sev).
 * Pagination defaults to the first ten rows; the date window binds only when both
 * bounds are present.
 *
 * @author birdbro
 */
@Data
public class ReportCompareCandidateQuery {

    /** One-based page number. */
    private Integer pageNum = 1;

    /** Page size. */
    private Integer pageSize = 10;

    /** OR quick search over patient name/accession/patient id/card number. */
    private String keyword;

    /** Exam item name contains filter. */
    private String examItemName;

    /** Booking-window start (inclusive; binds only with bookingEnd). */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate bookingStart;

    /** Booking-window end (inclusive; binds only with bookingStart). */
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate bookingEnd;
}
