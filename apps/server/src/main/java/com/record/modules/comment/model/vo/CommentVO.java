package com.record.modules.comment.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用评论返回对象。
 */
@Data
@Builder
@Schema(description = "通用评论返回对象")
public class CommentVO {

    @Schema(description = "评论 ID", example = "1")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "目标 ID", example = "101")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetId;

    @Schema(description = "评论用户 ID", example = "10001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    @Schema(description = "父评论 ID，顶级评论为空", example = "10")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;

    @Schema(description = "楼层根评论 ID，顶级评论为空", example = "10")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rootId;

    @Schema(description = "被回复账号 ID", example = "10002")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long replyAccountId;

    @Schema(description = "被回复人昵称", example = "李四")
    private String replyNickname;

    @Schema(description = "评论内容")
    private String content;

    @Schema(description = "评论用户昵称", example = "张三")
    private String nickname;

    @Schema(description = "评论用户头像", example = "avatar/xxx.jpg")
    private String avatarPath;

    @Schema(description = "发布 IP", example = "1.2.3.4")
    private String ip;

    @Schema(description = "发布地点", example = "广东省深圳市")
    private String locationName;

    @Schema(description = "发布平台：1=WEB 2=ADMIN 3=ANDROID", example = "1")
    private Integer platform;

    @Schema(description = "评论时间", example = "2026-03-21T21:10:00")
    private LocalDateTime createdAt;
}
