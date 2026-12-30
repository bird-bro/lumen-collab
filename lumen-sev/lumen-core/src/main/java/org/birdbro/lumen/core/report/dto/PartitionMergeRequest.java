package org.birdbro.lumen.core.report.dto;

import java.util.List;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

import lombok.Data;

/**
 * The merge request body (report-partition task 5): the kept row plus the rows folded
 * INTO it - the absorbed rows delete (real rows, no shadow flags).
 *
 * @author birdbro
 */
@Data
public class PartitionMergeRequest {

    /** The surviving report row (exam_report.id). */
    @NotNull
    private Integer repId;

    /** The rows folding INTO the kept row (deleted on success). */
    @NotEmpty
    private List<Integer> absorbedRepIds;
}
