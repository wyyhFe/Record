package com.record.modules.article.controller;

import com.record.common.model.ApiResponse;
import com.record.common.model.PageResult;
import com.record.modules.article.model.dto.ArticleUpsertRequest;
import com.record.modules.article.model.vo.ArticleVO;
import com.record.modules.article.service.ArticleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文章管理端接口（admin 后台编辑发布）。
 */
@Tag(name = "文章管理")
@RestController
@RequestMapping("/admin/articles")
public class AdminArticleController {

    private final ArticleService articleService;

    public AdminArticleController(ArticleService articleService) {
        this.articleService = articleService;
    }

    @Operation(summary = "新建文章")
    @PostMapping
    public ApiResponse<ArticleVO> create(@Valid @RequestBody ArticleUpsertRequest request) {
        return ApiResponse.success(articleService.create(request));
    }

    @Operation(summary = "更新文章")
    @PutMapping("/{id}")
    public ApiResponse<ArticleVO> update(@PathVariable Long id, @Valid @RequestBody ArticleUpsertRequest request) {
        return ApiResponse.success(articleService.update(id, request));
    }

    @Operation(summary = "文章详情（编辑回填）")
    @GetMapping("/{id}")
    public ApiResponse<ArticleVO> detail(@PathVariable Long id) {
        return ApiResponse.success(articleService.detail(id));
    }

    @Operation(summary = "管理端分页列表")
    @GetMapping
    public ApiResponse<PageResult<ArticleVO>> list(@RequestParam(required = false) Long categoryId,
                                                   @RequestParam(required = false) Integer published,
                                                   @RequestParam(required = false) Integer pinned,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(defaultValue = "1") long current,
                                                   @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.success(articleService.adminList(categoryId, published, pinned, keyword, current, size));
    }

    @Operation(summary = "删除文章（软删）")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        articleService.delete(id);
        return ApiResponse.success();
    }
}
