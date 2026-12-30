package org.birdbro.lumen.system.setting.service;

import java.util.List;
import java.util.Map;

import org.birdbro.lumen.system.setting.entity.ReportPartitionStrategy;

/**
 * The per-modality report partition strategy registry (report-partition coordination
 * doc 2026-12-30): the switch semantics live here - MERGE_ALL upserts the modality's
 * row, SPLIT_ALL soft-deletes it (the no-row split default is structural, the table
 * never carries a SPLIT_ALL state).
 *
 * @author birdbro
 */
public interface ReportPartitionStrategyService {

    /** Every live row ordered by modality - the console switch column's source. */
    List<ReportPartitionStrategy> listAll();

    /** The modality→strategy map of every live row - the internal read's payload. */
    Map<String, String> strategyMap();

    /**
     * The switch flip: MERGE_ALL inserts or updates the modality's row, SPLIT_ALL
     * soft-deletes it. Unknown tokens and blank modalities are refused.
     */
    void upsertSwitch(String modality, String strategy);
}
