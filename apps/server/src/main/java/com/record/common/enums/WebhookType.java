package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * IM 机器人类型（biz_user_notify_setting.webhook_type）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum WebhookType implements CodeEnum {
    /** 关闭（不投递 IM 通道）。 */
    OFF(0),
    /** 飞书自定义机器人。 */
    FEISHU(1),
    /** 钉钉自定义机器人。 */
    DINGTALK(2),
    /** 企业微信机器人。 */
    WECOM(3),
    /** 自定义（{title, content} 纯 JSON POST）。 */
    CUSTOM(4);

    @EnumValue
    @JsonValue
    private final int code;

    WebhookType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static WebhookType fromCode(int code) {
        for (WebhookType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown WebhookType code: " + code);
    }
}
