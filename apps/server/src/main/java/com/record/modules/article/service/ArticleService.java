package com.record.modules.article.service;

import com.record.common.model.PageResult;
import com.record.modules.article.model.dto.ArticleUpsertRequest;
import com.record.modules.article.model.vo.ArticleVO;
import com.record.modules.comment.model.dto.CommentCreateRequest;
import com.record.modules.comment.model.vo.CommentVO;

/**
 * 文章服务（编辑在 admin、浏览在 H5）。
 */
public interface ArticleService {

    /**
     * 新建文章（作者 = 当前登录账号）。
     */
    ArticleVO create(ArticleUpsertRequest request);

    /**
     * 更新文章（作者本人或管理员）。
     */
    ArticleVO update(Long articleId, ArticleUpsertRequest request);

    /**
     * 文章详情（admin 编辑回填：作者本人或管理员可读任意状态）。
     */
    ArticleVO detail(Long articleId);

    /**
     * 公开文章详情（C 端只读，浏览量 +1）。
     */
    ArticleVO publicDetail(Long articleId);

    /**
     * 软删除（作者本人或管理员）。
     */
    void delete(Long articleId);

    /**
     * 管理端分页列表（默认全部，可按分类/发布态/置顶/关键词过滤）。
     */
    PageResult<ArticleVO> adminList(Long categoryId, Integer published, Integer pinned, String keyword,
                                    long current, long size);

    /**
     * C 端公开列表：仅已发布；置顶优先，按发布时间倒序。
     */
    PageResult<ArticleVO> publicList(Long categoryId, String keyword, long current, long size);

    /**
     * 切换点赞（登录用户）。
     */
    void toggleLike(Long articleId);

    /**
     * 发表评论（校验已发布文章）。
     */
    void addComment(Long articleId, CommentCreateRequest request);

    /**
     * 删除评论（评论作者本人或文章作者可删）。
     */
    void deleteComment(Long commentId);

    /**
     * C 端评论列表。
     */
    PageResult<CommentVO> comments(Long articleId, int page, int size);

    /**
     * 某分类下已发布文章数（分类删除前防误删）。
     */
    long countPublishedByCategory(Long categoryId);
}
