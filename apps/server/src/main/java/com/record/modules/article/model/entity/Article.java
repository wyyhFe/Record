package com.record.modules.article.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 文章实体（富文本博客）。
 * 发布状态：0=未发布（仅后台可见） 1=已发布（公开）。未发布即草稿，无独立草稿态。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_article")
@Schema(description = "文章实体")
public class Article extends BaseEntity {

    @TableId
    @Schema(description = "文章 ID", example = "1")
    private Long id;

    @Schema(description = "作者账号 ID（后台发布账号）", example = "10001")
    private Long accountId;

    @Schema(description = "分类 ID", example = "1001")
    private Long categoryId;

    @Schema(description = "标题", example = "我的第一篇文章")
    private String title;

    @Schema(description = "摘要", example = "这是一篇关于生活的随笔")
    private String summary;

    @Schema(description = "正文（Markdown 源文）")
    private String content;

    @Schema(description = "封面图路径", example = "article/20261213/cover.jpg")
    private String coverPath;

    @Schema(description = "发布状态：0=未发布 1=已发布", example = "1")
    private Integer published;

    @Schema(description = "发布时间", example = "2026-12-13T10:00:00")
    private LocalDateTime publishedAt;

    @Schema(description = "是否置顶：1=是 0=否", example = "0")
    private Integer pinned;

    @Schema(description = "浏览量（简单 +1）", example = "42")
    private Integer viewCount;

    @Schema(description = "点赞数", example = "3")
    private Integer likeCount;

    @Schema(description = "评论数", example = "2")
    private Integer commentCount;

    @Schema(description = "软删除时间", example = "2026-12-13T22:00:00")
    private LocalDateTime deletedAt;
}
