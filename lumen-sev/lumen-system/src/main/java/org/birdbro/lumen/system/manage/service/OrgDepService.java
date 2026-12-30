package org.birdbro.lumen.system.manage.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;

import org.birdbro.lumen.system.manage.dto.CreateOrgDepRequest;
import org.birdbro.lumen.system.manage.dto.OrgDepPageQuery;
import org.birdbro.lumen.system.manage.dto.UpdateOrgDepRequest;
import org.birdbro.lumen.system.manage.dto.department.DepartmentInternalDetail;
import org.birdbro.lumen.system.manage.entity.OrgDep;

/**
 * Campus-scoped department management (org-management-redesign): CRUD on {@code org_dep}
 * plus the paginated table query. Departments anchor to live, enabled campuses; codes are
 * immutable and campus-scoped.
 *
 * @author birdbro
 */
public interface OrgDepService {

    /**
     * Creates a department for a live, enabled campus.
     *
     * @param request campus id + immutable code + display name + optional status
     * @return the database-generated id of the new row
     */
    Integer create(CreateOrgDepRequest request);

    /**
     * Partially updates a department. The code must match the stored code when present;
     * the target campus must be live and enabled.
     *
     * @param id      the department to update
     * @param request the fields to change
     * @return {@code Boolean.TRUE}
     */
    Boolean update(Integer id, UpdateOrgDepRequest request);

    /**
     * Sets only the lifecycle status (dedicated command, mirroring the org family's
     * {@code PUT /orgs/{id}/status}) - the focused patch touches no other column.
     *
     * @param id     the department to toggle
     * @param status {@code 1} enabled, {@code 0} disabled
     * @return {@code Boolean.TRUE}
     */
    Boolean setStatus(Integer id, Integer status);

    /**
     * Logically deletes a department.
     *
     * @param id the department to delete
     * @return {@code Boolean.TRUE}
     */
    Boolean delete(Integer id);

    /**
     * Legacy list contract: all live departments, or one org's rows when an owner is
     * supplied.
     *
     * @param orgId the owning org to scope by, or null for all orgs
     * @return the live department rows
     */
    List<OrgDep> list(Integer orgId);

    /**
     * Paginated department table query with optional campus, keyword, and status filters.
     *
     * @param query page and filter parameters
     * @return the deterministic department page
     */
    IPage<OrgDep> page(OrgDepPageQuery query);

    /**
     * INTERNAL machine read (department-code-binding): resolves one immutable,
     * enabled department code to its current database identity. Zero or ambiguous
     * enabled live matches answer null, so the consumer fails closed instead of
     * guessing a campus.
     *
     * @param code the stable department code
     * @return the slim internal department row, or null when not uniquely resolvable
     */
    DepartmentInternalDetail getInternalByCode(String code);
}
