package org.birdbro.lumen.feign.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL device-detail projection on the Feign wire: the ENDO 镜号 validation
 * and display-text fields.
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
