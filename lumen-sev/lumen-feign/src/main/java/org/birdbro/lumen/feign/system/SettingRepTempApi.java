package org.birdbro.lumen.feign.system;

import org.birdbro.common.core.R;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * The report-template INTERNAL Feign contract (us-report-workflow-sev batch 4, task
 * 4.1; design decision 4): the machine-facing template reads the US report surface
 * aggregates for the writing workbench - the modality-scoped template tree (folders +
 * leaves with the content summary 节计数) and one template's content (the skeleton
 * source the apply action rebuilds the section area from, ruling #9 - the server
 * exposes template content, the client owns the confirm-before-overwrite dialog). The
 * provider is lumen-system's internal setting family
 * {@code /api/v1/setting/internal/rep-temps/**} - X-Internal-Key guarded (the
 * internal exam-items family precedent; the console rep-temp endpoints stay JWT + perm
 * gated and are NOT this contract). The client REUSES the existing
 * {@code lumen.feign.system.url} target key (the room/number/user/exam-item family -
 * no new config family) and the consumer's context-wide {@code X-Internal-Key}
 * request interceptor; registered additively on the same scan surface as
 * {@code SettingExamItemApi} (no config edit beyond the clients list entry).
 *
 * <p>Degradation semantics: the TREE read degrades to the HONEST EMPTY tree (the
 * template panel is optional-for-correctness - the writing surface works without a
 * template library and the enter skeleton never depends on Feign), never a fabricated
 * panel; the CONTENT read is the apply's structure source, so it fail-closes on a null
 * answer - an empty skeleton merged after user confirmation would destroy the
 * operator's sections (the fail-closed shape reserved for structure-defining reads).</p>
 *
 * @author birdbro
 */
@FeignClient(name = "lumen-system-rep-temps", url = "${lumen.feign.system.url:}",
        fallback = SettingRepTempApiFallback.class)
public interface SettingRepTempApi {

    /**
     * Serves the PUBLIC template tree for one modality as the nested
     * {@code {id, name, flag, upId, sectionCount, children}} nodes (folders flag=0,
     * leaves flag=1; a leaf's {@code sectionCount} is the content summary 节计数).
     *
     * @param modality the dict-1024 modality token (e.g. US - the US station's scope)
     * @return the envelope carrying {@code data} = the nested tree roots
     */
    @GetMapping("/api/v1/setting/internal/rep-temps/tree")
    R<java.util.List<RepTempInternalNode>> listInternalTree(
            @RequestParam("modality") String modality);

    /**
     * Serves the DISTINCT public folder ids (flag=0, type=1, modality match, not
     * deleted) to expand for one order's exam items - the anchor-hit rule the backend
     * OWNS (us-template-body-expand-sev design D4): folders bound to the items' body
     * anchors (∪ body ancestors) plus their folder-ancestor chain and immediate child
     * folders. Dangling items and no-hit orders answer the EMPTY list (the degrade,
     * never an error); the fallback answers the same degraded empty face.
     *
     * @param modality the dict-1024 modality token (e.g. US - the US station's scope)
     * @param itemIds the order's exam-item ids
     * @return the envelope carrying {@code data} = the expand keys
     */
    @GetMapping("/api/v1/setting/internal/rep-temps/expand-keys")
    R<java.util.List<Integer>> listInternalExpandKeys(
            @RequestParam("modality") String modality,
            @RequestParam("itemIds") java.util.List<Integer> itemIds);

    /**
     * Serves one template's content (the skeleton source) as
     * {@code {id, name, version, sections:[{name, measures:[{code,label,unit,normal}]}]}}
     * - template-scoped rows only (missing / deleted / private / folder / prose rows
     * answer {@code data = null}, the omission IS the degrade).
     *
     * @param id the template node id
     * @return the envelope carrying {@code data} = the content, or null when absent
     */
    @GetMapping("/api/v1/setting/internal/rep-temps/{id}/content")
    R<RepTempInternalContent> getInternalContent(@PathVariable("id") Integer id);

    /**
     * Serves the PERSONAL template tree for one modality and explicit owner as the
     * nested {@code RepTempInternalNode} face. The owner is machine-supplied (resolved
     * from the report operator's JWT by the calling service); another owner's rows and
     * public rows are structurally unreachable.
     *
     * @param modality the dict-1024 modality token (e.g. US)
     * @param ownerUid the report operator's uid
     * @return the envelope carrying {@code data} = the nested tree roots
     */
    @GetMapping("/api/v1/setting/internal/rep-temps/personal/tree")
    R<java.util.List<RepTempInternalNode>> listInternalPersonalTree(
            @RequestParam("modality") String modality,
            @RequestParam("ownerUid") Integer ownerUid);

    /**
     * Serves one owned personal template's content. A structured row carries v3
     * sections; a prose row carries the empty section face plus the prose pair.
     *
     * @param id the template node id
     * @param ownerUid the report operator's uid
     * @return the envelope carrying {@code data} = the content, or null when absent
     */
    @GetMapping("/api/v1/setting/internal/rep-temps/personal/{id}/content")
    R<RepTempInternalContent> getInternalPersonalContent(
            @PathVariable("id") Integer id,
            @RequestParam("ownerUid") Integer ownerUid);

    /**
     * Creates one owned private template leaf through the setting domain. The modality,
     * optional parent, name, prose pair, and optional sections are validated by the
     * provider.
     *
     * @param request the machine create face carrying the explicit owner
     * @return the envelope carrying {@code data} = the new template id
     */
    @PostMapping("/api/v1/setting/internal/rep-temps/personal")
    R<Integer> createInternalPersonalTemplate(
            @RequestBody RepTempInternalPersonalCreateRequest request);
}
