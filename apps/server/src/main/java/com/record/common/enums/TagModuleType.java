package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 标签所属模块。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum TagModuleType implements CodeEnum {
    /** 日记标签。 */
    DIARY(1),
    /** 文章标签。 */
    ARTICLE(2);

    @EnumValue
    @JsonValue
    private final int code;

    TagModuleType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static TagModuleType fromCode(int code) {
        for (TagModuleType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown TagModuleType code: " + code);
    }
}
