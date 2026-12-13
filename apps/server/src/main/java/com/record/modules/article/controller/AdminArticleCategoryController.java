package com.record.modules.article.controller;

import com.record.common.model.ApiResponse;
import com.record.modules.article.model.dto.CategoryUpsertRequest;
import com.record.modules.article.model.vo.ArticleCategoryVO;
import com.record.modules.article.service.ArticleCategoryService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 文章分类管理端接口。
 */
@Tag(name = "文章分类管理")
@RestController
@RequestMapping("/admin/article-categories")
public class AdminArticleCategoryController {

    private final ArticleCategoryService categoryService;

    public AdminArticleCategoryController(ArticleCategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "扁平分类列表")
    @GetMapping
    public ApiResponse<List<ArticleCategoryVO>> list() {
        return ApiResponse.success(categoryService.list());
    }

    @Operation(summary = "新建分类")
    @PostMapping
    public ApiResponse<ArticleCategoryVO> create(@Valid @RequestBody CategoryUpsertRequest request) {
        return ApiResponse.success(categoryService.create(request));
    }

    @Operation(summary = "更新分类")
    @PutMapping("/{id}")
    public ApiResponse<ArticleCategoryVO> update(@PathVariable Long id,
                                                 @Valid @RequestBody CategoryUpsertRequest request) {
        return ApiResponse.success(categoryService.update(id, request));
    }

    @Operation(summary = "删除分类")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return ApiResponse.success();
    }
}
