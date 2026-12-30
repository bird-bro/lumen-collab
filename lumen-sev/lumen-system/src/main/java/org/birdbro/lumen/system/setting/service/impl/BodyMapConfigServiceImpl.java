package org.birdbro.lumen.system.setting.service.impl;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import org.birdbro.common.enums.ExceptionEnum;
import org.birdbro.common.exception.BusinessException;
import org.birdbro.common.utils.FileUtils;
import org.birdbro.lumen.system.setting.dto.BodyMapItem;
import org.birdbro.lumen.system.setting.dto.LesionTagItem;
import org.birdbro.lumen.system.setting.dto.LesionTagSaveRequest;
import org.birdbro.lumen.system.setting.entity.ExamBody;
import org.birdbro.lumen.system.setting.entity.ExamBodyLesionTag;
import org.birdbro.lumen.system.setting.entity.ExamBodyMap;
import org.birdbro.lumen.system.setting.mapper.DictTagColorMapper;
import org.birdbro.lumen.system.setting.mapper.ExamBodyLesionTagMapper;
import org.birdbro.lumen.system.setting.mapper.ExamBodyMapper;
import org.birdbro.lumen.system.setting.mapper.ExamBodyMapMapper;
import org.birdbro.lumen.system.setting.service.BodyMapConfigService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Implements the body-map/tag config CRUD with service-level anchors, the live
 * dictionary-backed palette and partial-unique-backed live-row uniqueness.
 *
 * @author birdbro
 */
@Service
public class BodyMapConfigServiceImpl implements BodyMapConfigService {

    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("png", "jpg", "jpeg", "webp");

    private final ExamBodyMapper examBodyMapper;
    private final ExamBodyMapMapper examBodyMapMapper;
    private final ExamBodyLesionTagMapper examBodyLesionTagMapper;

    private final DictTagColorMapper dictTagColorMapper;

    @Value("${upload.home}")
    private String uploadHome;

    @Value("${upload.avatar}")
    private String uploadAvatar;

    public BodyMapConfigServiceImpl(ExamBodyMapper examBodyMapper,
            ExamBodyMapMapper examBodyMapMapper,
            ExamBodyLesionTagMapper examBodyLesionTagMapper,
            DictTagColorMapper dictTagColorMapper) {
        this.examBodyMapper = examBodyMapper;
        this.examBodyMapMapper = examBodyMapMapper;
        this.examBodyLesionTagMapper = examBodyLesionTagMapper;
        this.dictTagColorMapper = dictTagColorMapper;
    }

    @Override
    public List<BodyMapItem> list(String modality) {
        List<ExamBody> bodies = examBodyMapper.selectList(
                new LambdaQueryWrapper<ExamBody>()
                        .eq(ExamBody::getModality, modality)
                        .orderByAsc(ExamBody::getSort)
                        .orderByAsc(ExamBody::getId));
        if (bodies.isEmpty()) {
            return List.of();
        }
        List<Integer> bodyIds = bodies.stream().map(ExamBody::getId)
                .collect(Collectors.toList());
        Map<Integer, ExamBodyMap> maps = examBodyMapMapper.selectList(
                        new LambdaQueryWrapper<ExamBodyMap>()
                                .in(ExamBodyMap::getBodyId, bodyIds))
                .stream().collect(Collectors.toMap(ExamBodyMap::getBodyId,
                        Function.identity(), (left, right) -> left));
        Map<Integer, List<ExamBodyLesionTag>> tags = examBodyLesionTagMapper
                .selectList(new LambdaQueryWrapper<ExamBodyLesionTag>()
                        .in(ExamBodyLesionTag::getBodyId, bodyIds)
                        .orderByAsc(ExamBodyLesionTag::getSortNo)
                        .orderByAsc(ExamBodyLesionTag::getId))
                .stream().collect(Collectors.groupingBy(ExamBodyLesionTag::getBodyId));
        return bodies.stream()
                .filter(body -> maps.containsKey(body.getId())
                        || tags.containsKey(body.getId()))
                .map(body -> BodyMapItem.builder()
                        .id(maps.containsKey(body.getId()) ? maps.get(body.getId()).getId()
                                : null)
                        .bodyId(body.getId())
                        .bodyName(body.getName())
                        .imageUrl(maps.containsKey(body.getId())
                                ? maps.get(body.getId()).getImageUrl() : null)
                        .updateTime(maps.containsKey(body.getId())
                                ? maps.get(body.getId()).getUpdateTime() : null)
                        .tags(tags.getOrDefault(body.getId(), List.of()).stream()
                                .map(this::toItem).collect(Collectors.toList()))
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Boolean upsertMap(Integer bodyId, MultipartFile file) {
        ExamBody body = requireBody(bodyId);
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "底图不能为空");
        }
        String extension = FileUtil.extName(file.getOriginalFilename());
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "仅支持 png/jpg/jpeg/webp 底图");
        }
        String url;
        try {
            url = FileUtils.uploadFile(file, uploadAvatar + java.io.File.separator
                    + new SimpleDateFormat("yyyy/MM/dd").format(new Date()), uploadHome);
        } catch (IOException e) {
            throw new BusinessException(ExceptionEnum.ERROR_B0001,
                    "上传底图失败: " + e.getMessage(), e);
        }
        if (StrUtil.isBlank(url)) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400, "底图不能为空");
        }
        ExamBodyMap current = examBodyMapMapper.selectOne(
                new LambdaQueryWrapper<ExamBodyMap>()
                        .eq(ExamBodyMap::getBodyId, body.getId())
                        .last("LIMIT 1"));
        if (current == null) {
            examBodyMapMapper.insert(ExamBodyMap.builder()
                    .bodyId(body.getId()).imageUrl(url).build());
        }
        else {
            current.setImageUrl(url);
            examBodyMapMapper.updateById(current);
        }
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean deleteMap(Integer bodyId) {
        requireBody(bodyId);
        examBodyMapMapper.delete(new LambdaQueryWrapper<ExamBodyMap>()
                .eq(ExamBodyMap::getBodyId, bodyId));
        return Boolean.TRUE;
    }

    @Override
    public List<LesionTagItem> listTags(Integer bodyId) {
        requireBody(bodyId);
        return examBodyLesionTagMapper.selectList(new LambdaQueryWrapper<ExamBodyLesionTag>()
                        .eq(ExamBodyLesionTag::getBodyId, bodyId)
                        .orderByAsc(ExamBodyLesionTag::getSortNo)
                        .orderByAsc(ExamBodyLesionTag::getId))
                .stream().map(this::toItem).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public LesionTagItem createTag(LesionTagSaveRequest request) {
        requireBody(request.getBodyId());
        requirePalette(request.getTagColor());
        requireNameAvailable(request.getBodyId(), request.getTagName(), null);
        ExamBodyLesionTag tag = ExamBodyLesionTag.builder()
                .bodyId(request.getBodyId())
                .tagName(request.getTagName())
                .tagColor(request.getTagColor())
                .coordX(request.getCoordX())
                .coordY(request.getCoordY())
                .sortNo(request.getSortNo())
                .build();
        examBodyLesionTagMapper.insert(tag);
        return toItem(tag);
    }

    @Override
    @Transactional
    public LesionTagItem updateTag(Integer id, LesionTagSaveRequest request) {
        ExamBodyLesionTag current = examBodyLesionTagMapper.selectById(id);
        if (current == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "标签 id " + id + " does not exist");
        }
        requireBody(request.getBodyId());
        requirePalette(request.getTagColor());
        requireNameAvailable(request.getBodyId(), request.getTagName(), id);
        current.setBodyId(request.getBodyId());
        current.setTagName(request.getTagName());
        current.setTagColor(request.getTagColor());
        current.setCoordX(request.getCoordX());
        current.setCoordY(request.getCoordY());
        current.setSortNo(request.getSortNo());
        examBodyLesionTagMapper.updateById(current);
        return toItem(current);
    }

    @Override
    @Transactional
    public Boolean deleteTag(Integer id) {
        ExamBodyLesionTag current = examBodyLesionTagMapper.selectById(id);
        if (current == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "标签 id " + id + " does not exist");
        }
        examBodyLesionTagMapper.deleteById(id);
        return Boolean.TRUE;
    }

    @Override
    @Transactional
    public Boolean deleteByBodyId(Integer bodyId) {
        examBodyMapMapper.delete(new LambdaQueryWrapper<ExamBodyMap>()
                .eq(ExamBodyMap::getBodyId, bodyId));
        examBodyLesionTagMapper.delete(new LambdaQueryWrapper<ExamBodyLesionTag>()
                .eq(ExamBodyLesionTag::getBodyId, bodyId));
        return Boolean.TRUE;
    }

    private ExamBody requireBody(Integer bodyId) {
        ExamBody body = examBodyMapper.selectById(bodyId);
        if (body == null) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "检查部位 " + bodyId + " 不存在");
        }
        return body;
    }

    private void requirePalette(String tagColor) {
        if (tagColor == null
                || dictTagColorMapper.countLiveTagColor(tagColor) == 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "颜色必须来自标记颜色字典");
        }
    }

    private void requireNameAvailable(Integer bodyId, String tagName, Integer excludeId) {
        Long count = examBodyLesionTagMapper.selectCount(
                new LambdaQueryWrapper<ExamBodyLesionTag>()
                        .eq(ExamBodyLesionTag::getBodyId, bodyId)
                        .eq(ExamBodyLesionTag::getTagName, tagName)
                        .ne(excludeId != null, ExamBodyLesionTag::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ExceptionEnum.ERROR_A0400,
                    "同一部位下标签名已存在: " + tagName);
        }
    }

    private LesionTagItem toItem(ExamBodyLesionTag tag) {
        return LesionTagItem.builder()
                .id(tag.getId())
                .bodyId(tag.getBodyId())
                .tagName(tag.getTagName())
                .tagColor(tag.getTagColor())
                .coordX(tag.getCoordX())
                .coordY(tag.getCoordY())
                .sortNo(tag.getSortNo())
                .updateTime(tag.getUpdateTime())
                .build();
    }
}
