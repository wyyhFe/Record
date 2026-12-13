package com.record.modules.comment.service;

import java.util.List;
import java.util.Map;

/**
 * 通用标签关联服务（日记/文章共用）。
 */
public interface TagRelService {

    /**
     * 查询某目标的标签 ID 列表。
     */
    List<Long> listTagIds(int targetType, Long targetId);

    /**
     * 批量查询多个目标的标签关系（目标 ID → 标签 ID 列表），消除 N+1。
     */
    Map<Long, List<Long>> listTagIdsGrouped(int targetType, List<Long> targetIds);

    /**
     * 全量覆盖某目标的标签关系（先删后插）。
     */
    void replace(int targetType, Long targetId, Long accountId, List<Long> tagIds);

    /**
     * 删除某目标的全部标签关系（文章/日记被删时清关联）。
     */
    void deleteByTarget(int targetType, Long targetId);
}
