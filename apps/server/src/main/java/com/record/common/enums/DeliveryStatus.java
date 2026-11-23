package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 通知投递状态（biz_notification_delivery.status）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum DeliveryStatus implements CodeEnum {
    /** 待投递。 */
    PENDING(1),
    /** 投递成功。 */
    SUCCESS(2),
    /** 投递失败（retry_count 记录重试次数）。 */
    FAILED(3);

    @EnumValue
    @JsonValue
    private final int code;

    DeliveryStatus(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static DeliveryStatus fromCode(int code) {
        for (DeliveryStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown DeliveryStatus code: " + code);
    }
}
