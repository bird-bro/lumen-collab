package org.birdbro.lumen.system.manage.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL user-list row (us-order-registrar-column task 1.2): the slim
 * {@code {id, name}} projection the user directory serves to service-to-service
 * consumers — the wire shape the {@code SystemUserApi} Feign clients read (the
 * {@code RoomInternalSummary} provider-side precedent; NEVER the full entity, whose
 * password column must not serialize).
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserInternalSummary {

    /** User id - the order's create_by registrar anchor. */
    private Integer id;

    /** User display name (the 检查医生 column's label). */
    private String name;

    /** Report-signature image path (the print sign strip's img source; nullable). */
    private String signature;
}
