package org.birdbro.lumen.system.setting.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.lumen.system.setting.dto.BodyCreateRequest;
import org.birdbro.lumen.system.setting.dto.BodyTreeNode;
import org.birdbro.lumen.system.setting.dto.BodyUpdateRequest;
import org.birdbro.lumen.system.setting.entity.ExamBody;
import org.birdbro.lumen.system.setting.entity.ExamItem;
import org.birdbro.lumen.system.setting.mapper.DictModalityMapper;
import org.birdbro.lumen.system.setting.mapper.ExamBodyMapper;
import org.birdbro.lumen.system.setting.mapper.ExamItemMapper;
import org.birdbro.lumen.system.setting.service.BodyMapConfigService;
import org.birdbro.lumen.system.setting.service.ExamBodyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link ExamBodyService} implementation - the body is unchanged from the former
 * concrete class (2026-11-13 all-services interface+impl ruling; injection points keep
 * autowiring the interface FQN, so controllers and tests are untouched).
 *
 * @author birdbro
 */
@Service
public class ExamBodyServiceImpl implements ExamBodyService {

    private final ExamBodyMapper examBodyMapper;
    private final ExamItemMapper examItemMapper;
    private final DictModalityMapper dictModalityMapper;
    /** The stage-D config cascade (body-delete dependents die together). */
    private final BodyMapConfigService bodyMapConfigService;

    public ExamBodyServiceImpl(ExamBodyMapper examBodyMapper,
            ExamItemMapper examItemMapper, DictModalityMapper dictModalityMapper,
            BodyMapConfigService bodyMapConfigService) {
        this.examBodyMapper = examBodyMapper;
        this.examItemMapper = examItemMapper;
        this.dictModalityMapper = dictModalityMapper;
        this.bodyMapConfigService = bodyMapConfigService;
    }

    @Override
    public List<BodyTreeNode> getList(String modality) {
        requireModality(modality);
        List<ExamBody> bodies = examBodyMapper.selectList(new LambdaQueryWrapper<ExamBody>()
                .eq(ExamBody::getModality, modality)
                .orderByAsc(ExamBody::getSort)
                .orderByAsc(ExamBody::getId));

        Map<Integer, BodyTreeNode> nodesById = new LinkedHashMap<>();
        for (ExamBody body : bodies) {
            BodyTreeNode node = new BodyTreeNode();
            BeanUtil.copyProperties(body, node);
            nodesById.put(body.getId(), node);
        }
        List<BodyTreeNode> roots = new java.util.ArrayList<>();
        for (BodyTreeNode node : nodesById.values()) {
            BodyTreeNode parent = node.getUpId() != null ? nodesById.get(node.getUpId()) : null;
            if (parent != null) {
                parent.getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    @Override
    public ExamBody getById(Integer id) {
        return examBodyMapper.selectById(id);
    }

    @Override
    public Integer create(BodyCreateRequest request) {
        requireModality(request.getModality());
        requireParentInModality(request.getUpId(), request.getModality(), null);

        ExamBody body = new ExamBody();
        BeanUtil.copyProperties(request, body, true);
        examBodyMapper.insert(body);
        return body.getId();
    }

    @Override
    public Boolean update(Integer id, BodyUpdateRequest request) {
        ExamBody current = examBodyMapper.selectById(id);
        if (current == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "body id " + id + " does not exist");
        }
        requireModality(request.getModality());
        requireParentInModality(request.getUpId(), request.getModality(), id);

        examBodyMapper.update(null, new LambdaUpdateWrapper<ExamBody>()
                .eq(ExamBody::getId, id)
                .set(ExamBody::getModality, request.getModality())
                .set(ExamBody::getUpId, request.getUpId())
                .set(ExamBody::getName, request.getName())
                .set(ExamBody::getCode, request.getCode())
                .set(ExamBody::getDeviceBodyPart, request.getDeviceBodyPart())
                .set(ExamBody::getSort, request.getSort())
                .set(ExamBody::getEnable, request.getEnable())
                .set(ExamBody::getRemark, request.getRemark()));
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean delete(Integer id) {
        ExamBody current = examBodyMapper.selectById(id);
        if (current == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "body id " + id + " does not exist");
        }
        Long childCount = examBodyMapper.selectCount(new LambdaQueryWrapper<ExamBody>()
                .eq(ExamBody::getUpId, id));
        if (childCount != null && childCount > 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "该部位下仍有 " + childCount + " 个子部位，请先移除子部位后再删除");
        }
        Long itemCount = examItemMapper.selectCount(new LambdaQueryWrapper<ExamItem>()
                .eq(ExamItem::getBodyId, id));
        if (itemCount != null && itemCount > 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "该部位仍被 " + itemCount + " 个检查项目引用，请先调整项目后再删除");
        }
        bodyMapConfigService.deleteByBodyId(id);
        examBodyMapper.deleteById(id);
        return Boolean.TRUE;
    }

    // ===================== shared guards =====================

    /**
     * The modality write guard: the value must be a live, enabled detail of dict 1024
     * 检查类型 (relocated from the retired ExamBodyGroupService - body-tree-unify).
     */
    @Override
    public void requireModality(String modality) {
        if (StrUtil.isBlank(modality)
                || dictModalityMapper.countLiveModality(modality) == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查类型 " + modality + " 不在模态词表（字典 1024）中");
        }
    }

    /** The parent anchor: a live BODY of the same modality (never the body itself). */
    private void requireParentInModality(Integer upId, String modality, Integer selfId) {
        if (upId == null) {
            return;
        }
        if (upId.equals(selfId)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "上级部位不能是部位自身");
        }
        ExamBody parent = examBodyMapper.selectById(upId);
        if (parent == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "上级部位 " + upId + " 不存在");
        }
        if (!parent.getModality().equals(modality)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "上级部位检查类型 " + parent.getModality() + " 与部位检查类型 "
                            + modality + " 不一致");
        }
    }
}
