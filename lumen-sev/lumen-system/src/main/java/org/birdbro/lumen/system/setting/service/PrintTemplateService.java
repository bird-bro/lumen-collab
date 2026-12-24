package org.birdbro.lumen.system.setting.service;

import java.util.List;

import org.birdbro.lumen.system.setting.dto.PrintTemplateSaveRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateUpdateRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;

/**
 * Print-template management (report-print-template batch 1 tasks 1.3/1.4): CRUD +
 * the renderer asset, under {@code /api/v1/setting/print-templates/**} with the
 * {@code setting:printTemp:*} perms family (the report-template endpoint
 * conventions: unified envelope, perms guard, soft delete).
 *
 * <ul>
 *   <li>every write normalizes the config server-side ({@code PrintConfigNormalizer}
 *       - clamps + defaults + unknown-key preservation); reads stay verbatim;</li>
 *   <li>the exam-type binding is SINGLE-SELECT (V68 - user ruling 2026-12-09): one
 *       template serves one dict-1024 modality, uniqueness per modality is a DB
 *       partial unique index - a conflict is rejected naming the holding template;
 *       the unbound row (modality NULL) IS the 通用 fallback;</li>
 *   <li>delete is a soft delete - the modality slot frees automatically.</li>
 * </ul>
 *
 * @author birdbro
 */
public interface PrintTemplateService {

    /** The live templates, id order, each with its bound modality token. */
    List<PrintTemplateVO> list();

    /** One template's detail (row + binding + full config); missing id refuses A0400. */
    PrintTemplateVO get(Integer id);

    /** Creates a template (modality may ride); returns the generated id. */
    Integer save(PrintTemplateSaveRequest request);

    /** Full-replaces name/title/config/enable/modality. */
    Boolean update(Integer id, PrintTemplateUpdateRequest request);

    /** Soft-deletes the template (its modality slot frees automatically). */
    Boolean delete(Integer id);

    /**
     * The self-contained renderer asset (HTML shell + layout script + CSS inlined -
     * design D1 single source): served raw (text/html, NOT the JSON envelope),
     * identical for every consumer (preview iframe, print view iframe, PDF assembly).
     */
    String rendererAsset();
}
