package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 打卡媒体类型（biz_checkin_media.media_type，当前仅图片）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum CheckinMediaType implements CodeEnum {
    /** 图片。 */
    IMAGE(1);

    @EnumValue
    @JsonValue
    private final int code;

    CheckinMediaType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static CheckinMediaType fromCode(int code) {
        for (CheckinMediaType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown CheckinMediaType code: " + code);
    }
}
