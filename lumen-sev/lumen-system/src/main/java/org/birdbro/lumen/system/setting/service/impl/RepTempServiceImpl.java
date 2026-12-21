package org.birdbro.lumen.system.setting.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.birdbro.common.core.pojo.user.UserHeader;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.SecurityUtils;
import org.birdbro.lumen.system.setting.dto.RepTempInternalContent;
import org.birdbro.lumen.system.setting.dto.RepTempInternalNode;
import org.birdbro.lumen.system.setting.dto.RepTempInternalPersonalCreateRequest;
import org.birdbro.lumen.system.setting.dto.TempCreateRequest;
import org.birdbro.lumen.system.setting.dto.TempPageQuery;
import org.birdbro.lumen.system.setting.dto.TempUpdateRequest;
import org.birdbro.lumen.system.setting.entity.ExamBody;
import org.birdbro.lumen.system.setting.entity.ExamItem;
import org.birdbro.lumen.system.setting.entity.RepTemp;
import org.birdbro.lumen.system.setting.entity.RepTempContent;
import org.birdbro.lumen.system.setting.entity.RepTempMeasure;
import org.birdbro.lumen.system.setting.entity.RepTempMeasureNormal;
import org.birdbro.lumen.system.setting.entity.RepTempSection;
import org.birdbro.lumen.system.setting.mapper.RepTempContentJsonbTypeHandler;
import org.birdbro.lumen.system.setting.mapper.RepTempMapper;
import org.birdbro.lumen.system.setting.mapper.ExamItemMapper;
import org.birdbro.lumen.system.setting.service.ExamBodyGroupService;
import org.birdbro.lumen.system.setting.service.ExamBodyService;
import org.birdbro.lumen.system.setting.service.RepTempService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * {@link RepTempService} implementation - the body is unchanged from the former
 * concrete class (2026-11-13 all-services interface+impl ruling; injection points keep
 * autowiring the interface FQN, so controllers and tests are untouched). The scope
 * constants resolve through the implemented interface. Structured-content writes ride
 * the D3/D8 rules (rep-template-structured-content) at the v3 pin (rep-temp-content-v3
 * 2026-12-03): a content-carrying request must target a template node with version 3
 * carrying NO retired prose keys, and the finding/impression pair rides the request
 * columns on EVERY form (the D1 set-null exclusivity is retired - user ruling
 * 2026-12-03: content 只存分节，所见/意见统一两列).
 *
 * <p>Scope-perm enforcement (rep-temp-scope-perms design D2): every surface asserts
 * the scope-keyed perm family via {@link #requireScopeFamily} - public (type=1)
 * rows demand {@code setting:temp:public:*}, private (type=2) rows the base
 * {@code setting:temp:*} family; create branches on the REQUEST's type before any
 * validation, update/delete branch on the ROW's stored type after the ownership load
 * (ownership first - a non-owner private write keeps its A0400), and public reads
 * demand {@code setting:temp:public:list}. The refusal throws
 * {@link AccessDeniedException} straight at the framework's {@code AuthDenyAdvice} -
 * the content-free A0301 envelope.</p>
 *
 * @author birdbro
 */
@Service
public class RepTempServiceImpl implements RepTempService {

    /**
     * Wrapper placeholder mapping so a wrapper-based jsonb write rides the jsonb
     * typeHandler - the plain {@code set(column, val)} placeholder would serialize
     * through pgjdbc's VARCHAR route and double-encode the object as a quoted scalar.
     */
    private static final String CONTENT_HANDLER_MAPPING =
            "typeHandler=" + RepTempContentJsonbTypeHandler.class.getName();

    private final RepTempMapper repTempMapper;
    private final ExamBodyGroupService examBodyGroupService;

    public RepTempServiceImpl(RepTempMapper repTempMapper,
            ExamBodyGroupService examBodyGroupService) {
        this.repTempMapper = repTempMapper;
        this.examBodyGroupService = examBodyGroupService;
    }

    /** Body lookup for the anchor guard + the bodyName echo (additive DI - the constructor stays byte-identical). */
    @Autowired
    private ExamBodyService examBodyService;

    /** Item lookup for the expand-keys anchor set (additive DI - the constructor stays byte-identical). */
    @Autowired
    private ExamItemMapper examItemMapper;

    @Override
    public List<Map<String, Object>> getTree(String modality, Integer type) {
        // D2: the PUBLIC tree demands the public:list family (the PRIVATE tree stays
        // governed by the class gate's base list perm).
        if (type != null && type == TYPE_PUBLIC) {
            requireScopeFamily(type, "list");
        }
        examBodyGroupService.requireModality(modality);
        List<RepTemp> rows = repTempMapper.selectList(
                scopeWrapper(modality, type).orderByAsc(RepTemp::getId));

        Map<Integer, Map<String, Object>> nodesById = new LinkedHashMap<>();
        List<Map<String, Object>> roots = new ArrayList<>();
        for (RepTemp row : rows) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", row.getId());
            node.put("name", row.getName());
            node.put("flag", row.getFlag());
            node.put("upId", row.getUpId());
            if (row.getFlag() != null && row.getFlag() == 0) {
                // Folder rows echo the anchor (null when unbound); template rows
                // carry NEITHER key (the anchor is folder-only, design D1).
                node.put("bodyId", row.getBodyId());
                node.put("bodyName", resolveBodyName(row.getBodyId()));
            }
            node.put("children", new ArrayList<Map<String, Object>>());
            nodesById.put(row.getId(), node);
        }
        for (RepTemp row : rows) {
            Map<String, Object> parent = row.getUpId() != null
                    ? nodesById.get(row.getUpId()) : null;
            if (parent != null) {
                ((List<Map<String, Object>>) parent.get("children")).add(nodesById.get(row.getId()));
            } else {
                roots.add(nodesById.get(row.getId()));
            }
        }
        return roots;
    }

    @Override
    public IPage<RepTemp> getPage(TempPageQuery query) {
        if (query.getType() != null && query.getType() == TYPE_PUBLIC) {
            requireScopeFamily(query.getType(), "list");
        }
        examBodyGroupService.requireModality(query.getModality());
        LambdaQueryWrapper<RepTemp> wrapper = scopeWrapper(query.getModality(), query.getType())
                .eq(RepTemp::getFlag, 1)
                .eq(RepTemp::getUpId, query.getUpId());
        if (query.getName() != null && !query.getName().isBlank()) {
            wrapper.like(RepTemp::getName, query.getName());
        }
        wrapper.orderByAsc(RepTemp::getId);
        IPage<RepTemp> page = repTempMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        for (RepTemp record : page.getRecords()) {
            record.setBodyName(resolveBodyName(record.getBodyId()));
        }
        return page;
    }

    @Override
    public Integer create(TempCreateRequest request) {
        // D2: the family assert branches on the REQUEST's type and runs BEFORE any
        // validation - a missing family refuses ahead of modality/content checks.
        requireScopeFamily(request.getType(), "create");
        examBodyGroupService.requireModality(request.getModality());
        guardContent(request.getFlag(), request.getContent());
        guardBodyAnchor(request.getType(), request.getFlag(), request.getBodyId(),
                request.getModality());

        RepTemp temp = new RepTemp();
        BeanUtil.copyProperties(request, temp, true);
        temp.setType(request.getType());
        if (request.getType() == TYPE_PRIVATE) {
            temp.setOwnerUid(requireCurrentUid());
        } else {
            temp.setOwnerUid(null);
        }
        // The pair rides the request columns on BOTH forms (D1 retired): copyProperties
        // already carried finding/impression - a structured row KEEPS its prose pair.
        repTempMapper.insert(temp);
        return temp.getId();
    }

    @Override
    public Boolean update(Integer id, TempUpdateRequest request) {
        // D2 order: ownership first, THEN the row's stored type decides the family -
        // a non-owner private write keeps its A0400, a family-missing public write
        // refuses A0301.
        RepTemp current = requireOwnedRow(id);
        requireScopeFamily(current.getType(), "update");
        examBodyGroupService.requireModality(request.getModality());
        guardContent(request.getFlag(), request.getContent());
        // The anchor validates against the ROW's stored scope (type is not editable)
        // and the REQUEST's post-replace flag/modality (both are).
        guardBodyAnchor(current.getType(), request.getFlag(), request.getBodyId(),
                request.getModality());

        LambdaUpdateWrapper<RepTemp> wrapper = new LambdaUpdateWrapper<RepTemp>()
                .eq(RepTemp::getId, id)
                .set(RepTemp::getModality, request.getModality())
                .set(RepTemp::getFlag, request.getFlag())
                .set(RepTemp::getUpId, request.getUpId())
                .set(RepTemp::getName, request.getName())
                // null bodyId unbinds - full-replace PUT semantics keep the write
                // unconditional (clearing is a normal update, never a skip).
                .set(RepTemp::getBodyId, request.getBodyId())
                // The pair rides the request columns on BOTH branches (D1 retired -
                // full-replace semantics keep writing the request text verbatim).
                .set(RepTemp::getFinding, request.getFinding())
                .set(RepTemp::getImpression, request.getImpression());
        if (request.getContent() != null) {
            // Structured row: the jsonb write rides the typeHandler through the
            // wrapper placeholder mapping (D4).
            wrapper.set(RepTemp::getContent, request.getContent(), CONTENT_HANDLER_MAPPING);
        } else {
            // D9 full-replace prose path - content NULL converts a structured row to
            // simple (sections dropped - destructive, spec-declared; the pair above
            // SURVIVES the conversion).
            wrapper.set(RepTemp::getContent, null);
        }
        repTempMapper.update(null, wrapper);
        return Boolean.TRUE;
    }

    @Override
    public Boolean delete(Integer id) {
        // D2 order: ownership first, then the row's stored type decides the family.
        RepTemp current = requireOwnedRow(id);
        requireScopeFamily(current.getType(), "delete");
        repTempMapper.deleteById(id);
        return Boolean.TRUE;
    }

    // ===================== machine-facing internal reads (us-report-workflow-sev b4) ====

    @Override
    public List<RepTempInternalNode> listInternalTree(String modality) {
        // the machine read carries NO session identity, so the PRIVATE owner-bound
        // scope is structurally unreachable - the internal tree answers the PUBLIC
        // rows only (the scopeWrapper's private arm would need a UserHeader). Unknown
        // modalities answer the honest EMPTY tree (no rows match; a display-optional
        // read degrades, never refuses).
        List<RepTemp> rows = repTempMapper.selectList(new LambdaQueryWrapper<RepTemp>()
                .eq(RepTemp::getModality, modality)
                .eq(RepTemp::getType, TYPE_PUBLIC)
                .orderByAsc(RepTemp::getId));
        return buildInternalTree(rows);
    }

    @Override
    public RepTempInternalContent getInternalContent(Integer id) {
        // TEMPLATE-scoped rows only: a missing / deleted (@TableLogic) / private /
        // folder / prose row answers NULL - the omission IS the degrade (the
        // exam-item internal list's dead-id semantics; the consumer fail-closes on
        // it, never fabricating an empty skeleton)
        RepTemp row = repTempMapper.selectById(id);
        if (row == null || row.getType() == null || row.getType() != TYPE_PUBLIC
                || row.getFlag() == null || row.getFlag() != 1
                || row.getContent() == null) {
            return null;
        }
        return RepTempInternalContent.builder()
                .id(row.getId())
                .name(row.getName())
                .version(row.getContent().getVersion())
                .sections(row.getContent().getSections())
                // rep-temp-content-v3: the prose pair rides the contract (additive) -
                // the apply backfills the writing surface's textareas from it.
                .finding(row.getFinding())
                .impression(row.getImpression())
                .build();
    }

    // ===================== machine-facing expand keys (us-template-body-expand-sev) ====

    @Override
    public List<Integer> listInternalExpandKeys(String modality, List<Integer> itemIds) {
        if (CollUtil.isEmpty(itemIds)) {
            return Collections.emptyList();
        }
        // D4 anchor set: the items' non-null body_id ∪ each body's up_id ancestor
        // chain (visited-set walk; the @TableLogic read omits dangling item ids, a
        // missing body ends its walk)
        Set<Integer> anchors = new LinkedHashSet<>();
        for (ExamItem item : examItemMapper.selectBatchIds(itemIds)) {
            Integer bodyId = item.getBodyId();
            Set<Integer> walked = new HashSet<>();
            while (bodyId != null && walked.add(bodyId)) {
                anchors.add(bodyId);
                ExamBody body = examBodyService.getById(bodyId);
                bodyId = body == null ? null : body.getUpId();
            }
        }
        if (anchors.isEmpty()) {
            return Collections.emptyList();
        }
        // hit folders: the modality's public folders bound to an anchor body
        List<RepTemp> hits = repTempMapper.selectList(new LambdaQueryWrapper<RepTemp>()
                .eq(RepTemp::getModality, modality)
                .eq(RepTemp::getType, TYPE_PUBLIC)
                .eq(RepTemp::getFlag, 0)
                .in(RepTemp::getBodyId, anchors));
        if (hits.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Integer> expanded = new LinkedHashSet<>();
        for (RepTemp hit : hits) {
            expanded.add(hit.getId());
            collectFolderAncestors(hit.getUpId(), expanded);
        }
        // EIS parity one-glance-deeper: the hit folders' immediate child FOLDERS only
        repTempMapper.selectList(new LambdaQueryWrapper<RepTemp>()
                .eq(RepTemp::getModality, modality)
                .eq(RepTemp::getType, TYPE_PUBLIC)
                .eq(RepTemp::getFlag, 0)
                .in(RepTemp::getUpId, hits.stream().map(RepTemp::getId)
                        .collect(Collectors.toList())))
                .forEach(child -> expanded.add(child.getId()));
        List<Integer> keys = new ArrayList<>(expanded);
        Collections.sort(keys);
        return keys;
    }

    /** The hit folder's up_id folder-ancestor chain (public folders only; a dead end stops the walk). */
    private void collectFolderAncestors(Integer upId, Set<Integer> expanded) {
        Set<Integer> walked = new HashSet<>();
        while (upId != null && walked.add(upId)) {
            RepTemp parent = repTempMapper.selectById(upId);
            if (parent == null || parent.getType() == null
                    || parent.getType() != TYPE_PUBLIC
                    || parent.getFlag() == null || parent.getFlag() != 0) {
                return;
            }
            expanded.add(upId);
            upId = parent.getUpId();
        }
    }

    // ===================== machine-facing personal endpoints (us-template-personal-sev) ====

    @Override
    public List<RepTempInternalNode> listInternalPersonalTree(String modality, Integer ownerUid) {
        requireOwnerUid(ownerUid);
        List<RepTemp> rows = repTempMapper.selectList(new LambdaQueryWrapper<RepTemp>()
                .eq(RepTemp::getModality, modality)
                .eq(RepTemp::getType, TYPE_PRIVATE)
                .eq(RepTemp::getOwnerUid, ownerUid)
                .orderByAsc(RepTemp::getId));
        return buildInternalTree(rows);
    }

    @Override
    public RepTempInternalContent getInternalPersonalContent(Integer id, Integer ownerUid) {
        requireOwnerUid(ownerUid);
        RepTemp row = repTempMapper.selectById(id);
        if (row == null || row.getType() == null || row.getType() != TYPE_PRIVATE
                || !ownerUid.equals(row.getOwnerUid())
                || row.getFlag() == null || row.getFlag() != 1) {
            return null;
        }
        RepTempContent content = row.getContent();
        return RepTempInternalContent.builder()
                .id(row.getId())
                .name(row.getName())
                .version(content == null ? 3 : content.getVersion())
                // A prose personal row answers an EMPTY section face - not a fabricated
                // section skeleton, only the ReportContent shape that carries the pair.
                .sections(content == null ? null : content.getSections())
                .finding(row.getFinding())
                .impression(row.getImpression())
                .build();
    }

    @Override
    public Integer createInternalPersonalTemplate(
            RepTempInternalPersonalCreateRequest request) {
        requireOwnerUid(request.getOwnerUid());
        examBodyGroupService.requireModality(request.getModality());
        validatePersonalParent(request.getUpId(), request.getModality(),
                request.getOwnerUid());

        RepTempContent content = null;
        if (request.getSections() != null) {
            if (request.getSections().isEmpty()) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "content.sections 不能为空");
            }
            content = RepTempContent.builder()
                    .version(3)
                    .sections(request.getSections())
                    .build();
            guardContent(1, content);
        }

        RepTemp temp = new RepTemp();
        temp.setType(TYPE_PRIVATE);
        temp.setOwnerUid(request.getOwnerUid());
        temp.setModality(request.getModality());
        temp.setFlag(1);
        temp.setUpId(request.getUpId());
        temp.setName(request.getName());
        temp.setFinding(request.getFinding());
        temp.setImpression(request.getImpression());
        temp.setContent(content);
        repTempMapper.insert(temp);
        return temp.getId();
    }

    /** Nested internal tree assembly shared by the public and personal read faces. */
    private List<RepTempInternalNode> buildInternalTree(List<RepTemp> rows) {
        Map<Integer, RepTempInternalNode> nodesById = new LinkedHashMap<>();
        List<RepTempInternalNode> roots = new ArrayList<>();
        for (RepTemp row : rows) {
            nodesById.put(row.getId(), RepTempInternalNode.builder()
                    .id(row.getId())
                    .name(row.getName())
                    .flag(row.getFlag())
                    .upId(row.getUpId())
                    .sectionCount(row.getContent() == null
                            || row.getContent().getSections() == null
                            ? null : row.getContent().getSections().size())
                    .children(new ArrayList<>())
                    .build());
        }
        for (RepTemp row : rows) {
            RepTempInternalNode parent = row.getUpId() != null
                    ? nodesById.get(row.getUpId()) : null;
            if (parent != null) {
                parent.getChildren().add(nodesById.get(row.getId()));
            } else {
                roots.add(nodesById.get(row.getId()));
            }
        }
        return roots;
    }

    /** Personal machine identity is explicit and non-null. */
    private void requireOwnerUid(Integer ownerUid) {
        if (ownerUid == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "ownerUid 不能为空");
        }
    }

    /** A personal parent must be the same owner's live folder in the same modality. */
    private void validatePersonalParent(Integer upId, String modality, Integer ownerUid) {
        if (upId == null) {
            return;
        }
        RepTemp parent = repTempMapper.selectById(upId);
        if (parent == null || parent.getType() == null || parent.getType() != TYPE_PRIVATE
                || !ownerUid.equals(parent.getOwnerUid())
                || parent.getFlag() == null || parent.getFlag() != 0
                || !parent.getModality().equals(modality)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "上级目录不存在或不可用");
        }
    }

    // ===================== enforcement =====================

    /**
     * D2 scope-family assert (rep-temp-scope-perms): the session authorities (the SAME
     * shape the {@code @PreAuthorize} pins see) must carry the perm family the scope
     * demands - a public (type=1) row demands {@code setting:temp:public:<op>}, a
     * private (type=2) row the base {@code setting:temp:<op>}. The refusal is
     * content-free: {@link AccessDeniedException} rides the framework
     * {@code AuthDenyAdvice} A0301 envelope - no row data, only the missing perm
     * string.
     */
    private void requireScopeFamily(Integer type, String op) {
        boolean publicScope = type != null && type == TYPE_PUBLIC;
        String required = (publicScope ? "setting:temp:public:" : "setting:temp:") + op;
        Authentication authentication = SecurityContextHolder.getContext()
                .getAuthentication();
        boolean granted = authentication != null && authentication.getAuthorities() != null
                && authentication.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .anyMatch(required::equals);
        if (!granted) {
            throw new AccessDeniedException((publicScope
                    ? "缺少公共模板权限: " : "缺少个人模板权限: ") + required);
        }
    }

    /**
     * D3/D8 content write guard (rep-temp-content-v3 2026-12-03): a content-carrying
     * request must target a TEMPLATE node (flag=1) and pin {@code version=3} - the
     * migrated-away shapes (a v1 plain-string normal refused at Jackson binding, or
     * any other version) are rejected, and the v2 prose keys are rejected NAMING the
     * field (never a silent strip - the section prose home died with the v2 shape and
     * the global impression home moved to the impression COLUMN). Sections'
     * non-emptiness and the nested name/code/label blanks ride the Bean Validation
     * cascade (@Valid on the DTOs); the service asserts what Bean Validation cannot
     * place - the version pin, the retired-key rejection, the directory refusal, and
     * the per-measure normal union rules (D2: range bounds independently nullable
     * with min ≤ max, text non-blank ≤64, kind grouping).
     */
    private void guardContent(Integer flag, RepTempContent content) {
        if (content == null) {
            return;
        }
        if (flag == null || flag == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "目录节点不允许携带 content");
        }
        if (content.getVersion() == null || content.getVersion() != 3) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "content.version 必须为 3");
        }
        guardRetiredKeys(content);
        guardNormalUnion(content);
    }

    /**
     * The retired v2 prose keys (rep-temp-content-v3 design D3): a write carrying
     * the v2 {@code sections[].finding} key or the v2 top-level {@code
     * content.impression} key is refused A0400 naming the field - the any-setter
     * capture on the entities keeps the wire keys the deleted fields used to hold,
     * so the dirty write surfaces at the API instead of being silently stripped.
     * Other unknown keys keep the ignore behavior (nothing else is declared).
     */
    private void guardRetiredKeys(RepTempContent content) {
        if (content.getRetiredKeys() != null
                && content.getRetiredKeys().containsKey("impression")) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "content.impression 为 v2 遗留键，意见统一走 impression 列（v3 已撤场）");
        }
        if (content.getSections() == null) {
            return;
        }
        for (RepTempSection section : content.getSections()) {
            if (section != null && section.getRetiredKeys() != null
                    && section.getRetiredKeys().containsKey("finding")) {
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "sections[].finding 为 v2 遗留键，所见统一走 finding 列（v3 已撤场）");
            }
        }
    }

    /**
     * The v2 normal-union rules (rep-temp-normal-range design D2): every
     * measures[].normal must be a valid tagged union - {@code range} with min/max as
     * independently nullable decimals (at least one end present, min ≤ max when both
     * are), or {@code text} non-blank and at most 64 characters; any other kind (or a
     * missing one) is refused. All refusals are A0400 naming the rule.
     */
    private void guardNormalUnion(RepTempContent content) {
        if (content.getSections() == null) {
            return;
        }
        for (RepTempSection section : content.getSections()) {
            if (section == null || section.getMeasures() == null) {
                continue;
            }
            for (RepTempMeasure measure : section.getMeasures()) {
                if (measure == null || measure.getNormal() == null) {
                    continue;
                }
                RepTempMeasureNormal normal = measure.getNormal();
                if (RepTempMeasureNormal.KIND_RANGE.equals(normal.getKind())) {
                    boolean hasMin = normal.getMin() != null;
                    boolean hasMax = normal.getMax() != null;
                    if (!hasMin && !hasMax) {
                        throw new BusinessException(ExceptionEnum.ERROR_A0400,
                                "正常范围区间两端不能同时为空");
                    }
                    if (hasMin && hasMax
                            && normal.getMin().compareTo(normal.getMax()) > 0) {
                        throw new BusinessException(ExceptionEnum.ERROR_A0400,
                                "正常范围最小值不能大于最大值");
                    }
                } else if (RepTempMeasureNormal.KIND_TEXT.equals(normal.getKind())) {
                    if (normal.getText() == null || normal.getText().isBlank()) {
                        throw new BusinessException(ExceptionEnum.ERROR_A0400,
                                "正常范围文本不能为空");
                    }
                    if (normal.getText().length() > 64) {
                        throw new BusinessException(ExceptionEnum.ERROR_A0400,
                                "正常范围文本长度不能超过 64");
                    }
                } else {
                    throw new BusinessException(ExceptionEnum.ERROR_A0400,
                            "正常范围 kind 必须为 range 或 text");
                }
            }
        }
    }

    /**
     * Body-anchor guard (us-template-body-expand 2026-12-21, design D1): a non-null
     * {@code bodyId} binds ONLY a public folder row (flag=0, type=1) to an ENABLED
     * {@code exam_body} of the row's modality - unknown / disabled / other-modality
     * refuses. Every refusal is content-free A0400 (no row data, no row mutated);
     * a null bodyId is the unbind/no-op and skips the lookup. The {@code type} rides
     * the ROW on update (scope is not editable) and the REQUEST on create; the
     * {@code flag}/{@code modality} are the post-replace values on both routes.
     */
    private void guardBodyAnchor(Integer type, Integer flag, Integer bodyId,
            String modality) {
        if (bodyId == null) {
            return;
        }
        if (type == null || type != TYPE_PUBLIC || flag == null || flag != 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "仅公共目录可绑定检查部位");
        }
        ExamBody body = examBodyService.getById(bodyId);
        if (body == null || body.getEnable() == null || body.getEnable() != 1
                || !body.getModality().equals(modality)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查部位不存在、未启用或不属于该检查类型");
        }
    }

    /** Display resolution of the anchor: exam_body.name by id (a dead body answers null - no data, no display). */
    private String resolveBodyName(Integer bodyId) {
        if (bodyId == null) {
            return null;
        }
        ExamBody body = examBodyService.getById(bodyId);
        return body == null ? null : body.getName();
    }

    /**
     * The scope wrapper: type=1 is the shared tree; type=2 ALWAYS adds the caller's
     * owner_uid - the caller's identity comes from the bridged UserHeader, so another
     * user's rows are structurally unreachable, not merely hidden.
     */
    private LambdaQueryWrapper<RepTemp> scopeWrapper(String modality, Integer type) {
        LambdaQueryWrapper<RepTemp> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RepTemp::getModality, modality);
        if (type != null && type == TYPE_PRIVATE) {
            wrapper.eq(RepTemp::getType, TYPE_PRIVATE)
                    .eq(RepTemp::getOwnerUid, requireCurrentUid());
        } else {
            wrapper.eq(RepTemp::getType, TYPE_PUBLIC);
        }
        return wrapper;
    }

    /** The write anchor: the row exists AND (private → the caller owns it). */
    private RepTemp requireOwnedRow(Integer id) {
        RepTemp current = repTempMapper.selectById(id);
        if (current == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "template node id " + id + " does not exist");
        }
        if (current.getType() == TYPE_PRIVATE
                && !current.getOwnerUid().equals(requireCurrentUid())) {
            // The refusal carries NO row content - ownership is not leaked.
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "个人模板仅归属人可操作");
        }
        return current;
    }

    /** The session identity (UserHeaderBridgeFilter derives it from the minted session). */
    private Integer requireCurrentUid() {
        UserHeader header = SecurityUtils.getUserHeader();
        if (header == null || header.getUid() == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "当前会话缺少用户身份");
        }
        return header.getUid();
    }
}
