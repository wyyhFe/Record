package com.record.modules.article.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 文章创建/更新请求体（admin 端）。
 */
@Data
@Schema(description = "文章创建/更新请求体")
public class ArticleUpsertRequest {

    @Schema(description = "标题", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Size(max = 255)
    private String title;

    @Schema(description = "摘要（留空则取正文纯文本前 160 字）")
    @Size(max = 512)
    private String summary;

    @Schema(description = "正文（Markdown 源文）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    private String content;

    @Schema(description = "分类 ID", example = "1001")
    private Long categoryId;

    @Schema(description = "封面图路径", example = "article/20261213/cover.jpg")
    private String coverPath;

    @Schema(description = "是否置顶：1=是 0=否", example = "0")
    private Integer pinned;

    @Schema(description = "是否发布：true=立即发布 false=存为未发布", example = "true")
    private Boolean published;

    @Schema(description = "关联标签 ID 列表")
    private List<Long> tagIds;
}
