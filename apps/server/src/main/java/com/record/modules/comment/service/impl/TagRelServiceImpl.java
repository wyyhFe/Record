package com.record.modules.comment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.comment.mapper.TagRelMapper;
import com.record.modules.comment.model.entity.TagRel;
import com.record.modules.comment.service.TagRelService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 通用标签关联服务实现。全量覆盖式写入，避免漏删历史标签。
 */
@Service
public class TagRelServiceImpl implements TagRelService {

    private final TagRelMapper tagRelMapper;

    public TagRelServiceImpl(TagRelMapper tagRelMapper) {
        this.tagRelMapper = tagRelMapper;
    }

    @Override
    public List<Long> listTagIds(int targetType, Long targetId) {
        if (targetId == null) {
            return List.of();
        }
        return tagRelMapper.selectList(new LambdaQueryWrapper<TagRel>()
                        .eq(TagRel::getTargetType, targetType)
                        .eq(TagRel::getTargetId, targetId))
                .stream()
                .map(TagRel::getTagId)
                .collect(Collectors.toList());
    }

    @Override
    public Map<Long, List<Long>> listTagIdsGrouped(int targetType, List<Long> targetIds) {
        if (targetIds == null || targetIds.isEmpty()) {
            return Map.of();
        }
        return tagRelMapper.selectList(new LambdaQueryWrapper<TagRel>()
                        .eq(TagRel::getTargetType, targetType)
                        .in(TagRel::getTargetId, targetIds))
                .stream()
                .collect(Collectors.groupingBy(TagRel::getTargetId,
                        Collectors.mapping(TagRel::getTagId, Collectors.toList())));
    }

    @Override
    public void replace(int targetType, Long targetId, Long accountId, List<Long> tagIds) {
        tagRelMapper.delete(new LambdaQueryWrapper<TagRel>()
                .eq(TagRel::getTargetType, targetType)
                .eq(TagRel::getTargetId, targetId));
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        tagIds.stream().distinct().forEach(tagId -> {
            TagRel rel = new TagRel();
            rel.setTargetType(targetType);
            rel.setTargetId(targetId);
            rel.setTagId(tagId);
            rel.setAccountId(accountId);
            tagRelMapper.insert(rel);
        });
    }

    @Override
    public void deleteByTarget(int targetType, Long targetId) {
        tagRelMapper.delete(new LambdaQueryWrapper<TagRel>()
                .eq(TagRel::getTargetType, targetType)
                .eq(TagRel::getTargetId, targetId));
    }
}
