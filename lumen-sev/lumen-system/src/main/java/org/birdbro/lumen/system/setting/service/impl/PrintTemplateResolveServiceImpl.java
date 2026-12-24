package org.birdbro.lumen.system.setting.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.lumen.system.setting.entity.PrintTemplate;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateMapper;
import org.birdbro.lumen.system.setting.service.PrintTemplateResolveService;
import org.springframework.stereotype.Service;

/**
 * {@link PrintTemplateResolveService} implementation (batch 1 task 1.5; V68
 * single-select re-anchor). Every dead branch (null/blank modality token, an
 * unbound modality, a template deleted after binding) degrades to the SAME
 * answer: the 通用 template - the live row with {@code modality IS NULL}, lowest
 * id first - never a fabricated config. {@code selectOne} respects
 * {@code @TableLogic}, so soft-deleted rows drop out of every branch.
 *
 * @author birdbro
 */
@Service
public class PrintTemplateResolveServiceImpl implements PrintTemplateResolveService {

    private final PrintTemplateMapper templateMapper;

    public PrintTemplateResolveServiceImpl(PrintTemplateMapper templateMapper) {
        this.templateMapper = templateMapper;
    }

    @Override
    public PrintTemplate resolve(String modality) {
        PrintTemplate bound = resolveThroughModality(modality);
        if (bound != null) {
            return bound;
        }
        // the 通用 fallback: the live row with NO modality (no enable filter -
        // the old default hop had none either); lowest id wins
        return templateMapper.selectOne(new LambdaQueryWrapper<PrintTemplate>()
                .isNull(PrintTemplate::getModality)
                .orderByAsc(PrintTemplate::getId)
                .last("LIMIT 1"));
    }

    /** The modality token → the bound template (V68: the modality column + the
     * partial unique index; null-safe, live rows only). */
    private PrintTemplate resolveThroughModality(String modality) {
        if (StrUtil.isBlank(modality)) {
            return null;
        }
        return templateMapper.selectOne(new LambdaQueryWrapper<PrintTemplate>()
                .eq(PrintTemplate::getModality, StrUtil.trim(modality))
                .last("LIMIT 1"));
    }
}
