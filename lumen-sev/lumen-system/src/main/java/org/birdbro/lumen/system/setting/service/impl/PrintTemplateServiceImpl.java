package org.birdbro.lumen.system.setting.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.system.setting.dto.BindingReplaceRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateSaveRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateUpdateRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;
import org.birdbro.lumen.system.setting.entity.PrintTemplate;
import org.birdbro.lumen.system.setting.entity.PrintTemplateType;
import org.birdbro.lumen.system.setting.entity.RepTemp;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateConfigJsonbTypeHandler;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateMapper;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateTypeMapper;
import org.birdbro.lumen.system.setting.mapper.RepTempMapper;
import org.birdbro.lumen.system.setting.service.PrintTemplateService;
import org.birdbro.lumen.system.setting.service.support.PrintConfigNormalizer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link PrintTemplateService} implementation (report-print-template batch 1). The
 * default switch and the binding replace ride transactions; the binding conflict
 * check names the holding template so the configurator can keep its editor open
 * with the conflict feedback (task 5.4's expected shape).
 *
 * @author birdbro
 */
@Service
public class PrintTemplateServiceImpl implements PrintTemplateService {

    /** Renderer asset classpath location (shell + script + CSS, design D1). */
    private static final String RENDERER_DIR = "/print-template/";
    private static final String SHELL_FILE = "print-shell.html";
    private static final String CSS_FILE = "print-renderer.css";
    private static final String JS_FILE = "print-renderer.js";
    private static final String CSS_MARKER = "/*__PRINT_RENDERER_CSS__*/";
    private static final String JS_MARKER = "/*__PRINT_RENDERER_JS__*/";

    /**
     * Wrapper placeholder mapping so a wrapper-based jsonb write rides the jsonb
     * typeHandler - the plain {@code set(column, val)} placeholder would serialize
     * through pgjdbc's VARCHAR route and double-encode the object as a quoted
     * scalar (the RepTempServiceImpl precedent).
     */
    private static final String CONFIG_HANDLER_MAPPING =
            "typeHandler=" + PrintTemplateConfigJsonbTypeHandler.class.getName();

    private final PrintTemplateMapper templateMapper;
    private final PrintTemplateTypeMapper typeMapper;
    private final RepTempMapper repTempMapper;

    public PrintTemplateServiceImpl(PrintTemplateMapper templateMapper,
            PrintTemplateTypeMapper typeMapper, RepTempMapper repTempMapper) {
        this.templateMapper = templateMapper;
        this.typeMapper = typeMapper;
        this.repTempMapper = repTempMapper;
    }

    @Override
    public List<PrintTemplateVO> list() {
        List<PrintTemplate> rows = templateMapper.selectList(
                new LambdaQueryWrapper<PrintTemplate>().orderByAsc(PrintTemplate::getId));
        Map<Integer, List<Integer>> bindings = bindingsByTemplate(null);
        List<PrintTemplateVO> out = new ArrayList<>();
        for (PrintTemplate row : rows) {
            PrintTemplateVO vo = new PrintTemplateVO();
            BeanUtil.copyProperties(row, vo, true);
            vo.setConfig(null);
            vo.setTypeIds(bindings.getOrDefault(row.getId(), Collections.emptyList()));
            out.add(vo);
        }
        return out;
    }

    @Override
    public PrintTemplateVO get(Integer id) {
        PrintTemplate row = requireTemplate(id);
        PrintTemplateVO vo = new PrintTemplateVO();
        BeanUtil.copyProperties(row, vo, true);
        vo.setTypeIds(bindingTypeIds(id));
        return vo;
    }

    @Override
    public Integer save(PrintTemplateSaveRequest request) {
        PrintTemplate template = new PrintTemplate();
        BeanUtil.copyProperties(request, template, true);
        template.setConfig(PrintConfigNormalizer.normalize(request.getConfig()));
        template.setIsDefault(0);
        template.setEnable(request.getEnable() == null ? 1 : request.getEnable());
        templateMapper.insert(template);
        return template.getId();
    }

    @Override
    public Boolean update(Integer id, PrintTemplateUpdateRequest request) {
        requireTemplate(id);
        LambdaUpdateWrapper<PrintTemplate> wrapper = new LambdaUpdateWrapper<PrintTemplate>()
                .eq(PrintTemplate::getId, id)
                .set(PrintTemplate::getName, request.getName())
                .set(PrintTemplate::getTitle, request.getTitle())
                .set(PrintTemplate::getConfig,
                        PrintConfigNormalizer.normalize(request.getConfig()),
                        CONFIG_HANDLER_MAPPING)
                .set(PrintTemplate::getEnable,
                        request.getEnable() == null ? 1 : request.getEnable());
        templateMapper.update(null, wrapper);
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean delete(Integer id) {
        requireTemplate(id);
        // unbind first (the spec scenario: soft delete also unbinds the exam types)
        typeMapper.delete(new LambdaQueryWrapper<PrintTemplateType>()
                .eq(PrintTemplateType::getTemplateId, id));
        templateMapper.deleteById(id);
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean replaceBindings(Integer id, BindingReplaceRequest request) {
        requireTemplate(id);
        Set<Integer> typeIds = new LinkedHashSet<>();
        if (request.getTypeIds() != null) {
            for (Integer typeId : request.getTypeIds()) {
                requireLiveDirectory(typeId);
                typeIds.add(typeId);
            }
        }
        // the conflict probe only makes sense against a NON-empty submitted set -
        // an empty full-replace unbinds everything (and must never see OTHER
        // templates' bindings as conflicts)
        if (CollUtil.isNotEmpty(typeIds)) {
            List<PrintTemplateType> conflicts = typeMapper.selectList(
                    new LambdaQueryWrapper<PrintTemplateType>()
                            .in(PrintTemplateType::getTypeId, typeIds)
                            .ne(PrintTemplateType::getTemplateId, id));
            if (CollUtil.isNotEmpty(conflicts)) {
                PrintTemplateType first = conflicts.get(0);
                PrintTemplate holder = templateMapper.selectById(first.getTemplateId());
                throw new BusinessException(ExceptionEnum.ERROR_A0400,
                        "检查类型 " + first.getTypeId() + " 已绑定至模板「"
                                + (holder == null ? first.getTemplateId() : holder.getName())
                                + "」");
            }
        }
        typeMapper.delete(new LambdaQueryWrapper<PrintTemplateType>()
                .eq(PrintTemplateType::getTemplateId, id));
        for (Integer typeId : typeIds) {
            typeMapper.insert(PrintTemplateType.builder()
                    .templateId(id).typeId(typeId).build());
        }
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean setDefault(Integer id) {
        requireTemplate(id);
        // clear-then-set inside ONE transaction: the partial unique index on the live
        // default would reject an overlapping window, and both statements commit or
        // roll back together (spec scenario "Default switch is atomic")
        templateMapper.update(null, new LambdaUpdateWrapper<PrintTemplate>()
                .eq(PrintTemplate::getIsDefault, 1)
                .ne(PrintTemplate::getId, id)
                .set(PrintTemplate::getIsDefault, 0));
        templateMapper.update(null, new LambdaUpdateWrapper<PrintTemplate>()
                .eq(PrintTemplate::getId, id)
                .set(PrintTemplate::getIsDefault, 1));
        return Boolean.TRUE;
    }

    @Override
    public String rendererAsset() {
        return readAsset(SHELL_FILE)
                .replace(CSS_MARKER, readAsset(CSS_FILE))
                .replace(JS_MARKER, readAsset(JS_FILE));
    }

    // ===================== internals =====================

    private PrintTemplate requireTemplate(Integer id) {
        PrintTemplate row = id == null ? null : templateMapper.selectById(id);
        if (row == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "打印模板不存在: " + id);
        }
        return row;
    }

    /** A binding anchor must be a LIVE rep_temp DIRECTORY row (flag=0, design D4). */
    private void requireLiveDirectory(Integer typeId) {
        RepTemp row = repTempMapper.selectById(typeId);
        if (row == null || row.getFlag() == null || row.getFlag() != 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查类型必须是报告模板目录行: " + typeId);
        }
    }

    private List<Integer> bindingTypeIds(Integer templateId) {
        List<PrintTemplateType> rows = typeMapper.selectList(
                new LambdaQueryWrapper<PrintTemplateType>()
                        .eq(PrintTemplateType::getTemplateId, templateId)
                        .orderByAsc(PrintTemplateType::getId));
        List<Integer> ids = new ArrayList<>();
        for (PrintTemplateType row : rows) {
            ids.add(row.getTypeId());
        }
        return ids;
    }

    /** Live bindings grouped per template (optionally restricted to one template). */
    private Map<Integer, List<Integer>> bindingsByTemplate(Integer templateId) {
        List<PrintTemplateType> rows = typeMapper.selectList(
                new LambdaQueryWrapper<PrintTemplateType>()
                        .eq(templateId != null, PrintTemplateType::getTemplateId, templateId)
                        .orderByAsc(PrintTemplateType::getId));
        Map<Integer, List<Integer>> grouped = new LinkedHashMap<>();
        for (PrintTemplateType row : rows) {
            grouped.computeIfAbsent(row.getTemplateId(), k -> new ArrayList<>())
                    .add(row.getTypeId());
        }
        return grouped;
    }

    private static String readAsset(String file) {
        try {
            return new String(new ClassPathResource(RENDERER_DIR + file).getInputStream()
                    .readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "渲染器资产缺失: " + RENDERER_DIR + file);
        }
    }
}
