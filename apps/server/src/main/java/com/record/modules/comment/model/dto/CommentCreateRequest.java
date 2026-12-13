package com.record.modules.comment.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发表评论请求体（通用：日记/文章共用）。
 */
@Data
@Schema(description = "发表评论请求体")
public class CommentCreateRequest {

    @Schema(description = "父评论 ID，回复评论时传入", example = "10")
    private Long parentId;

    @Schema(description = "评论内容", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Size(max = 2000)
    private String content;
}
