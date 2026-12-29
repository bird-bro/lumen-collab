package org.birdbro.lumen.feign.system;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL department-by-code row on the Feign wire (department-code-binding):
 * the slim projection station hosts need to resolve a stable department code to its
 * current database id without embedding a deployment-local ID.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DepartmentInternalDto {

    /** Current department id - the legacy room-validation match field. */
    private Integer id;

    /** Owning campus (org) id. */
    private Integer orgId;

    /** Stable, immutable department code. */
    private String code;

    /** Display name (diagnostic only; station behavior never matches by name). */
    private String name;

    /** Lifecycle status (1 = enabled). */
    private Integer status;
}
