package com.record.modules.article.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 文章分类创建/更新请求体（扁平分类）。
 */
@Data
@Schema(description = "文章分类创建/更新请求体")
public class CategoryUpsertRequest {

    @Schema(description = "分类名", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Size(max = 64)
    private String name;

    @Schema(description = "排序值（小在前）", example = "1")
    private Integer sortOrder;

    @Schema(description = "状态：1=启用 0=停用", example = "1")
    private Integer status;
}
