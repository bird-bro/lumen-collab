package org.birdbro.lumen.system.setting.dto;

import java.util.Date;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One base-map row plus its tag list and body anchor.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class BodyMapItem {

    private Integer id;

    private Integer bodyId;

    private String bodyName;

    private String imageUrl;

    private Date updateTime;

    private List<LesionTagItem> tags;
}
