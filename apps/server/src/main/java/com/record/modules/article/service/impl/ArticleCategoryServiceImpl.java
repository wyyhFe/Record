package com.record.modules.article.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.exception.ArticleException;
import com.record.modules.article.mapper.ArticleCategoryMapper;
import com.record.modules.article.model.dto.CategoryUpsertRequest;
import com.record.modules.article.model.entity.ArticleCategory;
import com.record.modules.article.model.vo.ArticleCategoryVO;
import com.record.modules.article.service.ArticleCategoryService;
import com.record.modules.article.service.ArticleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 文章分类服务实现（扁平分类，够用为止）。
 */
@Service
public class ArticleCategoryServiceImpl implements ArticleCategoryService {

    private final ArticleCategoryMapper categoryMapper;
    private final ArticleService articleService;

    public ArticleCategoryServiceImpl(ArticleCategoryMapper categoryMapper, ArticleService articleService) {
        this.categoryMapper = categoryMapper;
        this.articleService = articleService;
    }

    @Override
    public List<ArticleCategoryVO> list() {
        return categoryMapper.selectList(new LambdaQueryWrapper<ArticleCategory>()
                        .orderByDesc(ArticleCategory::getStatus)
                        .orderByAsc(ArticleCategory::getSortOrder)
                        .orderByAsc(ArticleCategory::getId))
                .stream().map(this::toVO).toList();
    }

    @Override
    public List<ArticleCategoryVO> publicList() {
        return categoryMapper.selectList(new LambdaQueryWrapper<ArticleCategory>()
                        .eq(ArticleCategory::getStatus, 1)
                        .orderByAsc(ArticleCategory::getSortOrder)
                        .orderByAsc(ArticleCategory::getId))
                .stream().map(this::toVO).toList();
    }

    @Override
    @Transactional
    public ArticleCategoryVO create(CategoryUpsertRequest request) {
        validateName(request.getName());
        ArticleCategory category = new ArticleCategory();
        apply(category, request);
        categoryMapper.insert(category);
        return toVO(category);
    }

    @Override
    @Transactional
    public ArticleCategoryVO update(Long categoryId, CategoryUpsertRequest request) {
        ArticleCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ArticleException("分类不存在");
        }
        validateName(request.getName());
        apply(category, request);
        categoryMapper.updateById(category);
        return toVO(category);
    }

    @Override
    @Transactional
    public void delete(Long categoryId) {
        ArticleCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new ArticleException("分类不存在");
        }
        long articles = articleService.countPublishedByCategory(categoryId);
        if (articles > 0) {
            throw new ArticleException("该分类下还有文章，无法删除");
        }
        categoryMapper.deleteById(categoryId);
    }

    private void apply(ArticleCategory category, CategoryUpsertRequest request) {
        category.setName(request.getName().trim());
        category.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        category.setStatus(request.getStatus() == null ? 1 : request.getStatus());
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new ArticleException("分类名不能为空");
        }
    }

    private ArticleCategoryVO toVO(ArticleCategory c) {
        return ArticleCategoryVO.builder()
                .id(c.getId())
                .name(c.getName())
                .sortOrder(c.getSortOrder())
                .status(c.getStatus())
                .build();
    }
}
