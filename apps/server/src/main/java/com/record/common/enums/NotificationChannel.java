package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 通知投递通道（biz_notification_delivery.channel）。
 * 微信通道（小程序订阅消息/公众号模板消息）已随 D6 去微信化移除。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum NotificationChannel implements CodeEnum {
    /** 站内信（H5 通知中心）。 */
    INBOX(1),
    /** 邮件（预留，D8 一期不实现发送器）。 */
    EMAIL(2),
    /** App 推送（预留，安卓/桌面端后续接入）。 */
    APP_PUSH(3),
    /** IM 机器人 webhook（飞书/钉钉/企微/自定义，按 biz_user_notify_setting 配置投递）。 */
    WEBHOOK(4);

    @EnumValue
    @JsonValue
    private final int code;

    NotificationChannel(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static NotificationChannel fromCode(int code) {
        for (NotificationChannel value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown NotificationChannel code: " + code);
    }
}
