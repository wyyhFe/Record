package com.record.modules.reminder.model.vo;

import com.record.common.enums.WebhookType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 提醒投递设置返回对象（IM 机器人 webhook）。
 */
@Data
@Builder
@Schema(description = "提醒投递设置返回对象")
public class NotifySettingVO {

    @Schema(description = "IM 机器人类型：0=OFF 1=FEISHU 2=DINGTALK 3=WECOM 4=CUSTOM", example = "1")
    private WebhookType webhookType;

    @Schema(description = "机器人 webhook 地址", example = "https://open.feishu.cn/open-apis/bot/v2/hook/xxx")
    private String webhookUrl;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;
}
