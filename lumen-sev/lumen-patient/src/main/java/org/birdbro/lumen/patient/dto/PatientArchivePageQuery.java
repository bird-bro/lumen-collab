package org.birdbro.lumen.patient.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.birdbro.framework.config.PageSizeConfig;

/**
 * Archive list query (patient-domain task 3.1): name substring, pinyin PREFIX
 * (LIKE 'x%', verbatim against the NORMALIZED space-stripped lowercase stored
 * pinyin - decision 11), exact pat_id, exact id_no, and phone substring - over
 * LIVE UNMERGED archives only (deleted = 0 via {@code @TableLogic}, merged_into
 * IS NULL), ordered id desc.
 *
 * @author birdbro
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class PatientArchivePageQuery extends PageSizeConfig {

    @ApiModelProperty("姓名包含过滤（LIKE contains）")
    private String name;

    @ApiModelProperty("拼音前缀过滤（LIKE 'x%'）")
    private String pinyin;

    @ApiModelProperty("平台患者号精确过滤")
    private String patId;

    @ApiModelProperty("证件号码精确过滤")
    private String idNo;

    @ApiModelProperty("就诊卡号精确过滤（patient-archive-correction-sev：卡号住在 "
            + "identifier 行 - type card，走 EXISTS 探针而非主表列）")
    private String cardNo;

    @ApiModelProperty("联系电话包含过滤")
    private String phone;
}
