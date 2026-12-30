package org.birdbro.lumen.system.setting.dto;

import javax.validation.constraints.NotBlank;

import lombok.Data;

/**
 * The 报告划分 switch flip body (report-partition-sev task 2.2): only the strategy
 * token rides the wire - the modality is the path variable.
 *
 * @author birdbro
 */
@Data
public class PartitionStrategyUpsertRequest {

    /** MERGE_ALL (switch on - upsert the row) or SPLIT_ALL (switch off - delete it). */
    @NotBlank
    private String strategy;
}
