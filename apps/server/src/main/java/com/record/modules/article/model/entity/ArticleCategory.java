package com.record.modules.article.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文章分类实体（扁平列表）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_article_category")
@Schema(description = "文章分类实体")
public class ArticleCategory extends BaseEntity {

    @TableId
    @Schema(description = "分类 ID", example = "1001")
    private Long id;

    @Schema(description = "分类名", example = "技术")
    private String name;

    @Schema(description = "排序值（小在前）", example = "1")
    private Integer sortOrder;

    @Schema(description = "状态：1=启用 0=停用", example = "1")
    private Integer status;
}
