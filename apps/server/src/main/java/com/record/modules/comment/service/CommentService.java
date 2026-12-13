package com.record.modules.comment.service;

import com.record.common.model.PageResult;
import com.record.common.util.ClientInfo;
import com.record.modules.comment.model.dto.CommentCreateRequest;
import com.record.modules.comment.model.entity.Comment;
import com.record.modules.comment.model.vo.CommentVO;

/**
 * 通用评论服务（日记/文章共用）。评论内容与来源信息在此统一落库。
 */
public interface CommentService {

    /**
     * 发表评论。parentId 非空时校验父评论归属并回填楼层根/被回复人。
     *
     * @return 已落库的评论实体（供调用方回写目标计数）
     */
    Comment add(int targetType, Long targetId, Long accountId, CommentCreateRequest request, ClientInfo client);

    /**
     * 查询评论（含软删除校验）。
     */
    Comment findById(Long commentId);

    /**
     * 软删除评论（权限由调用方校验）。
     */
    void delete(Long commentId);

    /**
     * 删除某目标的全部评论（目标被彻底删除时清理）。
     */
    void deleteByTarget(int targetType, Long targetId);

    /**
     * 分页查询某目标的评论（顶级 + 楼层子评论扁平返回，由前端按 rootId 组装）。
     */
    PageResult<CommentVO> list(int targetType, Long targetId, int page, int size);

    /**
     * 某目标的有效评论总数（不含软删、含隐藏）。
     */
    long count(int targetType, Long targetId);
}
