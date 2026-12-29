package org.birdbro.lumen.core.report.dto;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

import lombok.Data;

/**
 * The critical-value report body (us-report-critical-value-sev): the description is
 * doctor-entered free text; identities and timestamps resolve server-side.
 *
 * @author birdbro
 */
@Data
public class ReportCriticalValueRequest {
    @NotBlank(message = "请填写危急值")
    @Size(max = 255, message = "危急值描述过长")
    private String criticalText;
}
