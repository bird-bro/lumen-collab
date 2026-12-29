package org.birdbro.lumen.core.report.service;

/**
 * The department resolver for the print view's 申请科室. US supplies its registration
 * extension read; ENDO can omit the bean.
 *
 * @author birdbro
 */
public interface ReportApplyDeptResolver {

    /** Returns the order's applied department, or null on a degraded read. */
    String applyDept(Integer orderId);
}
