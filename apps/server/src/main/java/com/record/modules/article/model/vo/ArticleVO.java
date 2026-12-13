package com.record.modules.article.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文章返回对象。
 */
@Data
@Builder
@Schema(description = "文章返回对象")
public class ArticleVO {

    @Schema(description = "文章 ID", example = "1")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "作者账号 ID", example = "10001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long authorId;

    @Schema(description = "作者昵称", example = "wyh")
    private String authorNickname;

    @Schema(description = "作者头像路径", example = "avatar/xxx.jpg")
    private String authorAvatar;

    @Schema(description = "分类 ID", example = "1001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    @Schema(description = "分类名", example = "技术")
    private String categoryName;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "摘要")
    private String summary;

    @Schema(description = "正文（Markdown 源文，列表接口不返回）")
    private String content;

    @Schema(description = "封面图路径", example = "article/20261213/cover.jpg")
    private String coverPath;

    @Schema(description = "发布状态：0=未发布 1=已发布", example = "1")
    private Integer published;

    @Schema(description = "发布时间", example = "2026-12-13T10:00:00")
    private LocalDateTime publishedAt;

    @Schema(description = "是否置顶：1=是 0=否", example = "0")
    private Integer pinned;

    @Schema(description = "浏览量", example = "42")
    private Integer viewCount;

    @Schema(description = "点赞数", example = "3")
    private Integer likeCount;

    @Schema(description = "当前用户是否已点赞（详情接口返回）", example = "true")
    private Boolean liked;

    @Schema(description = "评论数", example = "2")
    private Integer commentCount;

    @Schema(description = "标签 ID 列表")
    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> tagIds;

    @Schema(description = "创建时间", example = "2026-12-13T10:00:00")
    private LocalDateTime createdAt;
}
