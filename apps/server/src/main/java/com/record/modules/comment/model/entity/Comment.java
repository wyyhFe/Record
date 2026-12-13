package com.record.modules.comment.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 通用评论实体（日记/文章共用）。
 * 目标语义：targetType 1=DIARY 2=ARTICLE；评论支持楼中楼（parentId/rootId/replyAccountId）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_comment")
@Schema(description = "通用评论记录")
public class Comment extends BaseEntity {

    @TableId
    @Schema(description = "评论 ID", example = "1")
    private Long id;

    @Schema(description = "目标类型：1=DIARY 2=ARTICLE", example = "2")
    private Integer targetType;

    @Schema(description = "目标 ID", example = "101")
    private Long targetId;

    @Schema(description = "评论账号 ID", example = "10001")
    private Long accountId;

    @Schema(description = "直接父评论 ID，顶级评论为空", example = "10")
    private Long parentId;

    @Schema(description = "楼层根评论 ID，顶级评论为空", example = "10")
    private Long rootId;

    @Schema(description = "被回复账号 ID（展示 @某人）", example = "10002")
    private Long replyAccountId;

    @Schema(description = "评论内容")
    private String content;

    @Schema(description = "评论点赞数（预留）", example = "0")
    private Integer likeCount;

    @Schema(description = "发布 IP", example = "1.2.3.4")
    private String ip;

    @Schema(description = "发布地点（逆地理地名）", example = "广东省深圳市")
    private String locationName;

    @Schema(description = "发布平台：1=WEB 2=ADMIN 3=ANDROID", example = "1")
    private Integer platform;

    @Schema(description = "发布设备/UA 摘要", example = "Mozilla/5.0 ...")
    private String device;

    @Schema(description = "状态：1=正常 0=隐藏", example = "1")
    private Integer status;

    @Schema(description = "软删除时间", example = "2026-03-21T22:00:00")
    private LocalDateTime deletedAt;
}
