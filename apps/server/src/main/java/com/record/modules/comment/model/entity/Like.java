package com.record.modules.comment.model.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通用点赞记录（日记/文章共用）。
 * 同一账号对同一目标只允许点赞一次（uk_like_target_account）。
 */
@Data
@TableName("biz_like")
@Schema(description = "通用点赞记录")
public class Like {

    @TableId
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "目标类型：1=DIARY 2=ARTICLE", example = "2")
    private Integer targetType;

    @Schema(description = "目标 ID", example = "101")
    private Long targetId;

    @Schema(description = "点赞账号 ID", example = "10001")
    private Long accountId;

    @Schema(description = "点赞 IP", example = "1.2.3.4")
    private String ip;

    @Schema(description = "点赞平台：1=WEB 2=ADMIN 3=ANDROID", example = "1")
    private Integer platform;

    @Schema(description = "点赞时间", example = "2026-03-21T21:10:00")
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
