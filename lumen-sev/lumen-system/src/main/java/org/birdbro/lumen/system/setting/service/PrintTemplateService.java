package org.birdbro.lumen.system.setting.service;

import java.util.List;

import org.birdbro.lumen.system.setting.dto.BindingReplaceRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateSaveRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateUpdateRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;

/**
 * Print-template management (report-print-template batch 1 tasks 1.3/1.4): CRUD +
 * exam-type binding full-replace + the atomic default switch + the renderer asset,
 * under {@code /api/v1/setting/print-templates/**} with the
 * {@code setting:printTemp:*} perms family (the report-template endpoint
 * conventions: unified envelope, perms guard, soft delete).
 *
 * <ul>
 *   <li>every write normalizes the config server-side ({@code PrintConfigNormalizer}
 *       - clamps + defaults + unknown-key preservation); reads stay verbatim;</li>
 *   <li>binding writes are FULL-REPLACE per template; uniqueness per exam type is
 *       enforced - a conflict is rejected naming the holding template;</li>
 *   <li>the default switch clears the previous default and sets the new one in ONE
 *       transaction - exactly one live default exists afterwards;</li>
 *   <li>delete is a soft delete that ALSO unbinds the template's exam types.</li>
 * </ul>
 *
 * @author birdbro
 */
public interface PrintTemplateService {

    /** The live templates, id order, each with its bound exam-type ids. */
    List<PrintTemplateVO> list();

    /** One template's detail (row + bindings + full config); missing id refuses A0400. */
    PrintTemplateVO get(Integer id);

    /** Creates a template (never default); returns the generated id. */
    Integer save(PrintTemplateSaveRequest request);

    /** Full-replaces name/title/config/enable; the default flag stays as stored. */
    Boolean update(Integer id, PrintTemplateUpdateRequest request);

    /** Soft-deletes the template AND unbinds its exam-type rows. */
    Boolean delete(Integer id);

    /**
     * Full-replaces the template's exam-type bindings. Every submitted id must be a
     * live rep_temp DIRECTORY row (flag=0); a type already bound to ANOTHER template
     * refuses A0400 naming the holder.
     */
    Boolean replaceBindings(Integer id, BindingReplaceRequest request);

    /**
     * Atomically makes the template THE default: the previous default's flag clears
     * and this one sets in one transaction (the partial unique index is the
     * race-safe backstop). Missing id refuses A0400.
     */
    Boolean setDefault(Integer id);

    /**
     * The self-contained renderer asset (HTML shell + layout script + CSS inlined -
     * design D1 single source): served raw (text/html, NOT the JSON envelope),
     * identical for every consumer (preview iframe, print view iframe, PDF assembly).
     */
    String rendererAsset();
}
