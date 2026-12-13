package com.record.modules.article.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 文章分类返回对象（扁平）。
 */
@Data
@Builder
@Schema(description = "文章分类返回对象")
public class ArticleCategoryVO {

    @Schema(description = "分类 ID", example = "1001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "分类名", example = "技术")
    private String name;

    @Schema(description = "排序值", example = "1")
    private Integer sortOrder;

    @Schema(description = "状态：1=启用 0=停用", example = "1")
    private Integer status;
}
