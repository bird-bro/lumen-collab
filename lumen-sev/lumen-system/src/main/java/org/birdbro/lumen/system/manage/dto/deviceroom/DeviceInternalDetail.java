package org.birdbro.lumen.system.manage.dto.deviceroom;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL device-detail projection for the ENDO report 镜号 validation.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DeviceInternalDetail {

    /** Device id. */
    private Integer id;

    /** Device name. */
    private String name;

    /** Device model. */
    private String model;

    /** Device type (dict-1024 token; ENDO is the report 镜号 source). */
    private String type;
}
