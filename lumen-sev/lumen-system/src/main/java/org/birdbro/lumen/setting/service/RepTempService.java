package org.birdbro.lumen.setting.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;

import org.birdbro.lumen.setting.dto.RepTempInternalContent;
import org.birdbro.lumen.setting.dto.RepTempInternalNode;
import org.birdbro.lumen.setting.dto.TempCreateRequest;
import org.birdbro.lumen.setting.dto.TempPageQuery;
import org.birdbro.lumen.setting.dto.TempUpdateRequest;
import org.birdbro.lumen.setting.entity.RepTemp;

/**
 * Report-template knowledge-base management (exam-setting-api task 5.1): the ONE-tree
 * model over {@code rep_temp} (flag 0 目录 / 1 模板) scoped per 检查类型 and split by
 * {@code type} (1 公共 / 2 个人). THE enforcement surface:
 *
 * <ul>
 *   <li>private (type=2) creates bind {@code owner_uid} SERVER-SIDE from the session's
 *       UserHeader - the request body's ownerUid is ignored;</li>
 *   <li>every type=2 read/write is owner-scoped - another user's private rows never
 *       render anywhere and their update/delete refuses A0400 without leaking
 *       content;</li>
 *   <li>public (type=1) rows ride the menu perms (the {@code @PreAuthorize} gates);</li>
 *   <li>structured content (rep-template-structured-content D1/D3/D8): a
 *       content-carrying request must target a template node (flag=1) with
 *       {@code version=1}; the write forces finding/impression NULL - content and
 *       the prose pair never coexist on a row, and a content-null full-replace
 *       over a structured row converts it back to prose (destructive).</li>
 * </ul>
 *
 * <p>Interface since the 2026-11-13 all-services interface+impl ruling (the
 * {@code impl/RepTempServiceImpl} body is unchanged from the former concrete class;
 * the scope constants ride the interface contract).</p>
 *
 * @author birdbro
 */
public interface RepTempService {

    /** Scope value of the PUBLIC tree (the shared knowledge base). */
    int TYPE_PUBLIC = 1;
    /** Scope value of the PRIVATE tree (one user's own phrases). */
    int TYPE_PRIVATE = 2;

    /**
     * The scope's full tree for one modality: private requests resolve to the caller's
     * OWN rows only; public requests return the shared tree. The tree assembles
     * service-side from the up_id references (roots = up_id-less nodes).
     */
    List<Map<String, Object>> getTree(String modality, Integer type);

    /**
     * The templates (flag=1) under one parent node of one scope, name-filtered and
     * paged - the right-pane table feed.
     */
    IPage<RepTemp> getPage(TempPageQuery query);

    /**
     * Creates a tree node; for type=2 the owner binds from the SESSION (the request
     * body never decides ownership); returns the database-generated id.
     */
    Integer create(TempCreateRequest request);

    /**
     * Full-replaces the editable surface (D9 null-aware). Scope/ownership stay as
     * stored (they are not editable); a private row refuses a non-owner. Carrying
     * {@code content} turns the row structured (prose pair stored NULL, D1);
     * {@code content: null} converts a structured row back to prose - sections are
     * dropped (destructive, spec-declared).
     */
    Boolean update(Integer id, TempUpdateRequest request);

    /** Logical delete; a private row refuses a non-owner. */
    Boolean delete(Integer id);

    /**
     * The machine-facing PUBLIC tree for one modality (us-report-workflow-sev batch 4,
     * task 4.1 - the internal {@code /api/v1/setting/internal/rep-temps/tree} family,
     * X-Internal-Key guarded): the nested typed nodes the US report surface aggregates
     * over Feign. The machine read carries NO session identity, so the PRIVATE
     * owner-bound scope is structurally unreachable - the tree answers the PUBLIC rows
     * only; a leaf carries the content summary (the section count 节计数), folders and
     * prose rows answer {@code sectionCount = null}. Unknown modalities answer the
     * honest EMPTY tree (a display-optional read degrades, never refuses).
     *
     * @param modality the dict-1024 modality token (e.g. US - the US station's scope)
     * @return the nested tree roots (never null)
     */
    List<RepTempInternalNode> listInternalTree(String modality);

    /**
     * The machine-facing content read (us-report-workflow-sev batch 4, task 4.1 - the
     * internal {@code /api/v1/setting/internal/rep-temps/{id}/content} family): the
     * skeleton source for one PUBLIC TEMPLATE row (the archived content model verbatim,
     * the template's own v2 version pin). Missing / deleted / private / folder / prose
     * rows answer NULL - the omission IS the degrade; the consumer fail-closes on it
     * (a fabricated empty skeleton merged after user confirmation would destroy the
     * operator's sections).
     *
     * @param id the template node id
     * @return the content, or null when the row is not a live public structured template
     */
    RepTempInternalContent getInternalContent(Integer id);
}
