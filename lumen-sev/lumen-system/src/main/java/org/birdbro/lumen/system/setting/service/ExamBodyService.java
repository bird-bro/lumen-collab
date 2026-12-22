package org.birdbro.lumen.system.setting.service;

import java.util.List;

import org.birdbro.lumen.system.setting.dto.BodyCreateRequest;
import org.birdbro.lumen.system.setting.dto.BodyTreeNode;
import org.birdbro.lumen.system.setting.dto.BodyUpdateRequest;
import org.birdbro.lumen.system.setting.entity.ExamBody;

/**
 * Body-part management (reshaped by body-tree-unify): CRUD over {@code exam_body} - the
 * ONE pure-tree dictionary (the group layer merged into top-level nodes by V73). A body
 * nests under a parent of the SAME modality (service-enforced, zero physical FKs);
 * {@code GET /list} returns the WHOLE up_id forest - former groups are ordinary
 * top-level nodes. Deletion is guarded twice: live child bodies, then live item
 * references - each refusal NAMES its blocking resource (部位/项目) so the console
 * surfaces it verbatim. Updates are D9 null-aware full-replaces.
 *
 * <p>Interface since the 2026-11-13 all-services interface+impl ruling (the
 * {@code impl/ExamBodyServiceImpl} body is unchanged from the former concrete
 * class). {@link #requireModality} relocated here from the retired
 * {@code ExamBodyGroupService} (body-tree-unify) - the modality vocabulary guard
 * shared by every sibling setting service.</p>
 *
 * @author birdbro
 */
public interface ExamBodyService {

    /** The modality's whole live body forest - the single-tree editor's table. */
    List<BodyTreeNode> getList(String modality);

    /** One body (the edit drawer's echo), or null when the id misses a live row. */
    ExamBody getById(Integer id);

    /** Creates a body; returns the database-generated id. */
    Integer create(BodyCreateRequest request);

    /** Full-replaces the editable surface (D9 null-aware); a missing id rejects A0400. */
    Boolean update(Integer id, BodyUpdateRequest request);

    /**
     * Logical delete, guarded by live children AND live item references - each refusal
     * names its blocking resource.
     */
    Boolean delete(Integer id);

    /**
     * The modality write guard: the value must be a live, enabled detail of dict 1024
     * 检查类型 - the setting domain defines NO vocabulary of its own (D5). Shared by
     * every sibling setting service.
     */
    void requireModality(String modality);
}
