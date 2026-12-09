package com.record.modules.reminder.model.dto;

import com.record.common.enums.WebhookType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 保存提醒投递设置请求体（IM 机器人 webhook）。
 */
@Data
@Schema(description = "提醒投递设置请求体")
public class NotifySettingRequest {

    @Schema(description = "IM 机器人类型：0=OFF 1=FEISHU 2=DINGTALK 3=WECOM 4=CUSTOM", example = "1")
    private WebhookType webhookType;

    @Schema(description = "机器人 webhook 地址", example = "https://open.feishu.cn/open-apis/bot/v2/hook/xxx")
    private String webhookUrl;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;
}
