package org.birdbro.lumen.feign.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL user-list row on the Feign wire (us-order-registrar-column task 1.2):
 * the slim {@code {id, name}} projection the system user directory serves - the
 * provider side is lumen-system's {@code /api/v1/system/internal/users/list} (the
 * {@code InternalUserController} family, the room-list precedent).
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
