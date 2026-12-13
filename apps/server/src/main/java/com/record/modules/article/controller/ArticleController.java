package com.record.modules.article.controller;

import com.record.common.model.ApiResponse;
import com.record.common.model.PageResult;
import com.record.modules.article.model.vo.ArticleCategoryVO;
import com.record.modules.article.model.vo.ArticleVO;
import com.record.modules.article.service.ArticleCategoryService;
import com.record.modules.article.service.ArticleService;
import com.record.modules.comment.model.dto.CommentCreateRequest;
import com.record.modules.comment.model.vo.CommentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 文章 C 端接口（H5 只读浏览 + 互动）。
 * 公开列表/详情匿名可读；发评论/点赞需登录；私密内容由 Service 校验。
 */
@Tag(name = "文章（C 端）")
@RestController
@RequestMapping("/articles")
public class ArticleController {

    private final ArticleService articleService;
    private final ArticleCategoryService categoryService;

    public ArticleController(ArticleService articleService, ArticleCategoryService categoryService) {
        this.articleService = articleService;
        this.categoryService = categoryService;
    }

    @Operation(summary = "公开分类列表（仅启用；sort_order 升序）")
    @GetMapping("/categories")
    public ApiResponse<List<ArticleCategoryVO>> categories() {
        return ApiResponse.success(categoryService.publicList());
    }

    @Operation(summary = "公开文章列表（已发布；置顶优先，发布时间倒序）")
    @GetMapping
    public ApiResponse<PageResult<ArticleVO>> list(@RequestParam(required = false) Long categoryId,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") long current,
                                                   @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.success(articleService.publicList(categoryId, keyword, current, size));
    }

    @Operation(summary = "公开文章详情（浏览量 +1）")
    @GetMapping("/{id}")
    public ApiResponse<ArticleVO> detail(@PathVariable Long id) {
        return ApiResponse.success(articleService.publicDetail(id));
    }

    @Operation(summary = "切换点赞")
    @PostMapping("/{id}/like")
    public ApiResponse<Void> like(@PathVariable Long id) {
        articleService.toggleLike(id);
        return ApiResponse.success();
    }

    @Operation(summary = "发表评论")
    @PostMapping("/{id}/comments")
    public ApiResponse<Void> comment(@PathVariable Long id, @Valid @RequestBody CommentCreateRequest request) {
        articleService.addComment(id, request);
        return ApiResponse.success();
    }

    @Operation(summary = "评论列表（楼中楼扁平返回）")
    @GetMapping("/{id}/comments")
    public ApiResponse<PageResult<CommentVO>> comments(@PathVariable Long id,
                                                       @RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.success(articleService.comments(id, page, size));
    }

    @Operation(summary = "删除评论（评论者或文章作者）")
    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@PathVariable Long commentId) {
        articleService.deleteComment(commentId);
        return ApiResponse.success();
    }
}
