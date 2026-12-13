package com.record.modules.comment.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 通用标签关联实体（日记/文章共用）。
 * 标签定义仍走 biz_user_tag / biz_tag_template（moduleType 区分模块）。
 */
@Data
@TableName("biz_tag_rel")
@Schema(description = "通用标签关联记录")
public class TagRel {

    @TableId
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "目标类型：1=DIARY 2=ARTICLE", example = "2")
    private Integer targetType;

    @Schema(description = "目标 ID", example = "101")
    private Long targetId;

    @Schema(description = "标签 ID（biz_user_tag.id）", example = "5")
    private Long tagId;

    @Schema(description = "标签归属账号 ID", example = "10001")
    private Long accountId;
}
