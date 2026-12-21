package org.birdbro.lumen.feign.system;

import java.util.Collections;

import org.birdbro.common.core.R;

import org.springframework.stereotype.Component;

/**
 * The fallback of the report-template internal contract (us-report-workflow-sev batch
 * 4, task 4.1; design decision 4): the TREE read degrades to the HONEST EMPTY tree - a
 * template panel is optional-for-correctness (the writing surface works without a
 * template library; the enter skeleton never depends on Feign, the batch-2 empty
 * content skeleton), so the degraded panel shows an empty tree instead of failing (the
 * user LIST fallback's honest empty semantics). The CONTENT read answers null - the
 * consumer FAIL-CLOSES on it (an empty skeleton merged after user confirmation would
 * destroy the operator's sections; the fail-closed shape is reserved for
 * structure-defining reads, which the apply is).
 *
 * @author birdbro
 */
@Component
public class SettingRepTempApiFallback implements SettingRepTempApi {

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(SettingRepTempApiFallback.class);

    @Override
    public R<java.util.List<RepTempInternalNode>> listInternalTree(String modality) {
        // the degradation WARNING (the brief's 空树 + 警告): the Sentinel-routed degrade
        // point in production - the tree answers the honest empty face and the outage
        // surfaces in the log
        log.warn("模板树内部读降级为空树（lumen-system 设置域不可达）: modality={}", modality);
        return R.ofSuccess(Collections.emptyList());
    }

    @Override
    public R<java.util.List<Integer>> listInternalExpandKeys(String modality,
            java.util.List<Integer> itemIds) {
        // DEGRADED empty-list form (us-template-body-expand-sev D4): the expansion is
        // display-optional - the caller translates degrade → empty and the tree keeps
        // its default face.
        log.warn("模板目录展开键内部读降级为空（lumen-system 设置域不可达）: modality={}, itemIds={}",
                modality, itemIds);
        return R.ofSuccess(Collections.emptyList());
    }

    @Override
    public R<java.util.List<RepTempInternalNode>> listInternalPersonalTree(
            String modality, Integer ownerUid) {
        // the personal tree has the same optional-for-correctness semantics as the
        // public tree: the panel degrades to the honest empty face.
        log.warn("个人模板树内部读降级为空树（lumen-system 设置域不可达）: modality={}, ownerUid={}",
                modality, ownerUid);
        return R.ofSuccess(Collections.emptyList());
    }

    @Override
    public R<RepTempInternalContent> getInternalPersonalContent(Integer id, Integer ownerUid) {
        // FAIL-CLOSED: the apply's structure source never fabricates a skeleton.
        log.warn("个人模板 content 内部读降级为 null（lumen-system 设置域不可达，消费方 fail-closed）:"
                        + " id={}, ownerUid={}", id, ownerUid);
        return R.ofSuccess(null);
    }

    @Override
    public R<Integer> createInternalPersonalTemplate(
            RepTempInternalPersonalCreateRequest request) {
        // FAIL-CLOSED: a save must never pretend to succeed when the provider is down.
        log.warn("个人模板创建降级为失败（lumen-system 设置域不可达）: ownerUid={}",
                request == null ? null : request.getOwnerUid());
        return R.ofFail("A0500", "模板保存服务不可用");
    }

    @Override
    public R<RepTempInternalContent> getInternalContent(Integer id) {
        // FAIL-CLOSED (no fabricated skeleton): the null answer rides the same warning
        log.warn("模板 content 内部读降级为 null（lumen-system 设置域不可达，消费方 fail-closed）: id={}",
                id);
        return R.ofSuccess(null);
    }
}
