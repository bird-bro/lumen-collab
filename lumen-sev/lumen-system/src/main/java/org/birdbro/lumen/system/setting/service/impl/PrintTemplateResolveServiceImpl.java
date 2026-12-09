package org.birdbro.lumen.system.setting.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.birdbro.lumen.system.setting.entity.PrintTemplate;
import org.birdbro.lumen.system.setting.entity.PrintTemplateType;
import org.birdbro.lumen.system.setting.entity.RepTemp;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateMapper;
import org.birdbro.lumen.system.setting.mapper.PrintTemplateTypeMapper;
import org.birdbro.lumen.system.setting.mapper.RepTempMapper;
import org.birdbro.lumen.system.setting.service.PrintTemplateResolveService;
import org.springframework.stereotype.Service;

/**
 * {@link PrintTemplateResolveService} implementation (batch 1 task 1.5). Every dead
 * chain row (missing/deleted writing template, a non-template row, a root-less
 * directory, an unbound or template-deleted binding) degrades to the SAME answer:
 * the live default template (the spec fallback rule) - never a fabricated config.
 * {@code selectById}/{@code selectOne} respect {@code @TableLogic}, so soft-deleted
 * rows drop out of every branch.
 *
 * @author birdbro
 */
@Service
public class PrintTemplateResolveServiceImpl implements PrintTemplateResolveService {

    private final PrintTemplateMapper templateMapper;
    private final PrintTemplateTypeMapper typeMapper;
    private final RepTempMapper repTempMapper;

    public PrintTemplateResolveServiceImpl(PrintTemplateMapper templateMapper,
            PrintTemplateTypeMapper typeMapper, RepTempMapper repTempMapper) {
        this.templateMapper = templateMapper;
        this.typeMapper = typeMapper;
        this.repTempMapper = repTempMapper;
    }

    @Override
    public PrintTemplate resolve(Integer repTempId) {
        PrintTemplate bound = resolveThroughChain(repTempId);
        if (bound != null) {
            return bound;
        }
        return templateMapper.selectOne(new LambdaQueryWrapper<PrintTemplate>()
                .eq(PrintTemplate::getIsDefault, 1)
                .last("LIMIT 1"));
    }

    /** The repTempId → writing template → directory → binding chain, null-safe. */
    private PrintTemplate resolveThroughChain(Integer repTempId) {
        if (repTempId == null) {
            return null;
        }
        RepTemp writing = repTempMapper.selectById(repTempId);
        if (writing == null || writing.getFlag() == null || writing.getFlag() != 1
                || writing.getUpId() == null) {
            return null;
        }
        PrintTemplateType binding = typeMapper.selectOne(
                new LambdaQueryWrapper<PrintTemplateType>()
                        .eq(PrintTemplateType::getTypeId, writing.getUpId())
                        .last("LIMIT 1"));
        if (binding == null) {
            return null;
        }
        return templateMapper.selectById(binding.getTemplateId());
    }
}
