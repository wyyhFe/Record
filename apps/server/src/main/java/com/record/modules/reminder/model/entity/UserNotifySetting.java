package com.record.modules.reminder.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.WebhookType;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户提醒投递设置实体（biz_user_notify_setting）。
 * <p>站内信（INBOX）始终投递；本表只控制额外的 IM 机器人通道。
 * 一个账号一行（uk_account），未配置时按"关闭"处理。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_user_notify_setting")
@Schema(description = "用户提醒投递设置实体")
public class UserNotifySetting extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "所属账号 ID", example = "10001")
    private Long accountId;

    @Schema(description = "IM 机器人类型：0=OFF 1=FEISHU 2=DINGTALK 3=WECOM 4=CUSTOM")
    private WebhookType webhookType;

    @Schema(description = "机器人 webhook 地址")
    private String webhookUrl;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;
}
