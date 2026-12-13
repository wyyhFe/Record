package com.record.modules.comment.service;

import com.record.common.util.ClientInfo;

/**
 * 通用点赞服务（日记/文章共用）。同一账号对同一目标唯一。
 */
public interface LikeService {

    /**
     * 切换点赞：已赞则取消，否则新增。
     *
     * @return true=当前已点赞，false=已取消
     */
    boolean toggle(int targetType, Long targetId, Long accountId, ClientInfo client);

    /**
     * 当前账号是否已点赞。
     */
    boolean isLiked(int targetType, Long targetId, Long accountId);

    /**
     * 某目标的点赞总数。
     */
    long count(int targetType, Long targetId);

    /**
     * 删除某目标的全部点赞（目标被彻底删除时清理）。
     */
    void deleteByTarget(int targetType, Long targetId);
}
