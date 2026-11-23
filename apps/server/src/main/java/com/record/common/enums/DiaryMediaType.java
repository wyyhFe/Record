package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 日记媒体类型（biz_diary_media.media_type）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum DiaryMediaType implements CodeEnum {
    /** 图片。 */
    IMAGE(1),
    /** 视频。 */
    VIDEO(2),
    /** 音频。 */
    AUDIO(3);

    @EnumValue
    @JsonValue
    private final int code;

    DiaryMediaType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static DiaryMediaType fromCode(int code) {
        for (DiaryMediaType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown DiaryMediaType code: " + code);
    }
}
