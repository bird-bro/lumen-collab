package org.birdbro.lumen.core.exam;

/**
 * The report partition strategy port seam (report-partition-sev task 3.1; spec delta
 * exam-workflow-kernel "Report Partition Strategy Source"): the ONLY way the kernel
 * learns a modality's report partition strategy. The per-modality registry lives in
 * the setting domain behind the internal strategy map endpoint; consuming services
 * adapt this port to it (Feign in the kernel adapter, mirroring the
 * {@code NumberIssuerPortAdapter} precedent). The kernel never stores strategies.
 *
 * <p>Fail-closed contract: a port failure REFUSES the registration — no fallback ever
 * guesses a partition (a silently merged or split real exam is worse than a refused
 * one). A modality with NO configured row resolves to {@code SPLIT_ALL}: split is the
 * no-configuration default and MERGE_ALL exists only as an explicit row.</p>
 *
 * @author birdbro
 */
public interface ReportPartitionStrategyPort {

    /**
     * Resolves the partition strategy for the given modality scope.
     *
     * @param modality the modality token (dict 模态 1024 VALUE); blank resolves the
     *                 no-scope default
     * @return {@code MERGE_ALL} or {@code SPLIT_ALL} (absent configuration = SPLIT_ALL)
     * @throws org.birdbro.common.exception.BusinessException when the strategy source
     *         is unreachable or answers without data (fail-closed)
     */
    String resolveStrategy(String modality);
}
