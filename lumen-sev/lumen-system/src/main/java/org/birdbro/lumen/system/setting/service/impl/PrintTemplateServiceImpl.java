package org.birdbro.lumen.system.setting.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.system.setting.dto.PrintTemplateSaveRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateUpdateRequest;
import org.birdbro.lumen.system.setting.dto.PrintTemplateVO;
import org.birdbro.lumen.system.setting.entity.PrintTemplate;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateConfigJsonbTypeHandler;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateMapper;
import org.birdbro.lumen.system.setting.service.PrintTemplateService;
import org.birdbro.lumen.system.setting.service.support.PrintConfigNormalizer;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link PrintTemplateService} implementation (report-print-template batch 1).
 * The exam-type binding is SINGLE-SELECT (V68 - user ruling 2026-12-09): one
 * template serves one dict-1024 modality, uniqueness per modality is the DB
 * partial unique index; the conflict probe still names the holding template so
 * the configurator keeps its editor open with the conflict feedback. No explicit
 * default exists (print-template-unbound-fallback): the modality-NULL row is the
 * 通用 fallback.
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

    public PrintTemplateServiceImpl(PrintTemplateMapper templateMapper) {
        this.templateMapper = templateMapper;
    }

    @Override
    public List<PrintTemplateVO> list() {
        List<PrintTemplate> rows = templateMapper.selectList(
                new LambdaQueryWrapper<PrintTemplate>().orderByAsc(PrintTemplate::getId));
        List<PrintTemplateVO> out = new ArrayList<>();
        for (PrintTemplate row : rows) {
            PrintTemplateVO vo = new PrintTemplateVO();
            BeanUtil.copyProperties(row, vo, true);
            vo.setConfig(null);
            out.add(vo);
        }
        return out;
    }

    @Override
    public PrintTemplateVO get(Integer id) {
        PrintTemplate row = requireTemplate(id);
        PrintTemplateVO vo = new PrintTemplateVO();
        BeanUtil.copyProperties(row, vo, true);
        return vo;
    }

    @Override
    public Integer save(PrintTemplateSaveRequest request) {
        String modality = normalizeModality(request.getModality());
        requireModalityFree(null, modality);
        PrintTemplate template = new PrintTemplate();
        BeanUtil.copyProperties(request, template, true);
        template.setModality(modality);
        template.setConfig(PrintConfigNormalizer.normalize(request.getConfig()));
        template.setEnable(request.getEnable() == null ? 1 : request.getEnable());
        templateMapper.insert(template);
        return template.getId();
    }

    @Override
    public Boolean update(Integer id, PrintTemplateUpdateRequest request) {
        requireTemplate(id);
        String modality = normalizeModality(request.getModality());
        requireModalityFree(id, modality);
        LambdaUpdateWrapper<PrintTemplate> wrapper = new LambdaUpdateWrapper<PrintTemplate>()
                .eq(PrintTemplate::getId, id)
                .set(PrintTemplate::getName, request.getName())
                .set(PrintTemplate::getTitle, request.getTitle())
                .set(PrintTemplate::getConfig,
                        PrintConfigNormalizer.normalize(request.getConfig()),
                        CONFIG_HANDLER_MAPPING)
                .set(PrintTemplate::getEnable,
                        request.getEnable() == null ? 1 : request.getEnable())
                .set(PrintTemplate::getModality, modality);
        templateMapper.update(null, wrapper);
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean delete(Integer id) {
        requireTemplate(id);
        // soft delete only - the modality slot frees automatically (the partial
        // unique index spans LIVE rows)
        templateMapper.deleteById(id);
        return Boolean.TRUE;
    }

    @Override
    public String rendererAsset() {
        return readAsset(SHELL_FILE)
                .replace(CSS_MARKER, readAsset(CSS_FILE))
                .replace(JS_MARKER, readAsset(JS_FILE));
    }

    // ===================== internals =====================

    /** Single-select conflict probe (V68): a modality held by ANOTHER live template
     * refuses A0400 naming the holder; the DB partial unique index backstops the race. */
    private void requireModalityFree(Integer selfId, String modality) {
        if (StrUtil.isBlank(modality)) {
            return;
        }
        PrintTemplate holder = templateMapper.selectOne(new LambdaQueryWrapper<PrintTemplate>()
                .eq(PrintTemplate::getModality, modality)
                .ne(selfId != null, PrintTemplate::getId, selfId)
                .last("LIMIT 1"));
        if (holder != null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查类型 " + modality + " 已绑定至模板「" + holder.getName() + "」");
        }
    }

    /** The binding token: trimmed, ≤16 chars (the V66 shape), blank = null (通用). */
    private static String normalizeModality(String modality) {
        String token = StrUtil.trimToEmpty(modality);
        if (StrUtil.isNotEmpty(token) && token.length() > 16) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查类型必须是 dict-1024 modality VALUE: " + modality);
        }
        return StrUtil.emptyToNull(token);
    }

    private PrintTemplate requireTemplate(Integer id) {
        PrintTemplate row = id == null ? null : templateMapper.selectById(id);
        if (row == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "打印模板不存在: " + id);
        }
        return row;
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
