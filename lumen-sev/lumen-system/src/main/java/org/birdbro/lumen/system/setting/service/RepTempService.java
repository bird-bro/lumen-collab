package org.birdbro.lumen.system.setting.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.core.metadata.IPage;

import org.birdbro.lumen.system.setting.dto.RepTempInternalContent;
import org.birdbro.lumen.system.setting.dto.RepTempInternalNode;
import org.birdbro.lumen.system.setting.dto.TempCreateRequest;
import org.birdbro.lumen.system.setting.dto.TempPageQuery;
import org.birdbro.lumen.system.setting.dto.TempUpdateRequest;
import org.birdbro.lumen.system.setting.entity.RepTemp;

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
 *   <li>structured content (rep-template-structured-content D3/D8, v3 per
 *       rep-temp-content-v3 2026-12-03): a content-carrying request must target a
 *       template node (flag=1) with {@code version=3} and NO retired v2 prose keys
 *       ({@code sections[].finding} / top-level {@code content.impression} - both
 *       rejected naming the field); the finding/impression pair rides the request
 *       columns on EVERY form (the D1 set-null exclusivity is retired), and a
 *       content-null full-replace over a structured row converts it back to a
 *       simple row KEEPING the pair (sections dropped - destructive).</li>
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
     * {@code content} turns the row structured (the prose pair rides the request
     * columns - v3, D1 retired); {@code content: null} converts a structured row
     * back to a simple row KEEPING the pair - sections are dropped (destructive,
     * spec-declared).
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
     * skeleton source for one PUBLIC TEMPLATE row (the v3 measurement skeleton
     * verbatim, the template's own v3 version pin) PLUS the row's finding/impression
     * prose pair (rep-temp-content-v3 - the apply backfills from it). Missing /
     * deleted / private / folder / simple (content NULL) rows answer NULL - the
     * omission IS the degrade; the consumer fail-closes on it (a fabricated empty
     * skeleton merged after user confirmation would destroy the operator's sections).
     *
     * @param id the template node id
     * @return the content, or null when the row is not a live public structured template
     */
    RepTempInternalContent getInternalContent(Integer id);

    /**
     * The machine-facing expand-keys read (us-template-body-expand-sev batch 2, task
     * 3.1; design D4): the DISTINCT public folder ids (flag=0, type=1, modality match,
     * not deleted) the caller's template tree should expand for one order's exam
     * items. Anchor set = the items' non-null {@code exam_item.body_id} ∪ each body's
     * {@code exam_body.up_id} ancestor chain; hits = public folders bound to an anchor
     * body; expanded = hits ∪ their {@code up_id} folder-ancestor chain ∪ their
     * immediate child folders (EIS parity: one glance deeper). Dangling item ids are
     * skipped; no hits / empty input answer the EMPTY list - the read never errors on
     * resolution gaps.
     *
     * @param modality the dict-1024 modality token (e.g. US - the US station's scope)
     * @param itemIds the order's exam-item ids
     * @return the distinct expand keys, ascending (never null)
     */
    List<Integer> listInternalExpandKeys(String modality, List<Integer> itemIds);

    // ===================== machine-facing personal endpoints (us-template-personal-sev) ====

    /**
     * The machine-facing PERSONAL tree for one modality and owner (the internal
     * {@code /api/v1/setting/internal/rep-temps/personal/tree} family). Unlike the
     * public internal read, the owner identity is the machine request's explicit
     * ownerUid; another user's rows and public rows are structurally unreachable.
     *
     * @param modality the dict-1024 modality token (e.g. US)
     * @param ownerUid the report operator's uid resolved by the calling service
     * @return the nested tree roots (possibly empty, never null)
     */
    List<RepTempInternalNode> listInternalPersonalTree(String modality, Integer ownerUid);

    /**
     * The machine-facing PERSONAL content read: one owned TEMPLATE row's skeleton
     * source. Structured rows answer their v3 sections; prose rows answer an EMPTY
     * section list plus the prose pair so the report apply remains useful. Folders,
     * dead rows, foreign rows, and public rows answer null (the omission IS the
     * degrade).
     *
     * @param id the template node id
     * @param ownerUid the report operator's uid resolved by the calling service
     * @return the content face, or null when the row is not an owned template
     */
    RepTempInternalContent getInternalPersonalContent(Integer id, Integer ownerUid);

    /**
     * Creates one private TEMPLATE leaf for the machine-requested owner. The modality,
     * optional same-owner personal folder, name, prose pair, and optional sections are
     * validated; the structured sections become a v3 {@code RepTempContent}.
     *
     * @param request the machine create face carrying the explicit owner uid
     * @return the database-generated id
     */
    Integer createInternalPersonalTemplate(
            org.birdbro.lumen.system.setting.dto.RepTempInternalPersonalCreateRequest request);
}
