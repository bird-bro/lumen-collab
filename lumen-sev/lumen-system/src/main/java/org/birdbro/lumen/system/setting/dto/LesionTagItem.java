package org.birdbro.lumen.system.setting.dto;

import java.math.BigDecimal;
import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The lesion-tag HTTP face (names match the pinned frontend contract).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LesionTagItem {

    private Integer id;

    private Integer bodyId;

    private String tagName;

    private String tagColor;

    private BigDecimal coordX;

    private BigDecimal coordY;

    private Integer sortNo;

    private Date updateTime;
}
