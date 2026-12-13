package com.record.modules.article.service;

import com.record.modules.article.model.dto.CategoryUpsertRequest;
import com.record.modules.article.model.vo.ArticleCategoryVO;

import java.util.List;

/**
 * 文章分类服务（扁平分类）。
 */
public interface ArticleCategoryService {

    /**
     * 扁平分类列表（启用在前，sort_order 升序）。
     */
    List<ArticleCategoryVO> list();

    /**
     * 公开分类列表（仅启用，sort_order 升序）—— H5 分类 tab。
     */
    List<ArticleCategoryVO> publicList();

    ArticleCategoryVO create(CategoryUpsertRequest request);

    ArticleCategoryVO update(Long categoryId, CategoryUpsertRequest request);

    void delete(Long categoryId);
}
