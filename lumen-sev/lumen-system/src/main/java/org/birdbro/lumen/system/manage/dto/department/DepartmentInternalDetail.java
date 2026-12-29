package org.birdbro.lumen.system.manage.dto.department;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * The INTERNAL department-by-code row (department-code-binding): the slim projection
 * station hosts need to resolve a stable department code to its current database id.
 * The provider answers null for zero or ambiguous enabled live matches, never a guess.
 *
 * @author birdbro
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DepartmentInternalDetail {

    /** Current department id. */
    private Integer id;

    /** Owning campus (org) id. */
    private Integer orgId;

    /** Stable, immutable department code. */
    private String code;

    /** Display name (diagnostic only). */
    private String name;

    /** Lifecycle status (1 = enabled). */
    private Integer status;
}
