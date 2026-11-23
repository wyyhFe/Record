package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 日记可见范围。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 * 注意：列表筛选值 ALL 是查询条件，不是本枚举取值。
 */
public enum VisibilityType implements CodeEnum {
    /** 仅自己可见。 */
    PRIVATE(1),
    /** 共享成员可见。 */
    SHARED(2),
    /** 公开可见。 */
    PUBLIC(3);

    @EnumValue
    @JsonValue
    private final int code;

    VisibilityType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static VisibilityType fromCode(int code) {
        for (VisibilityType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown VisibilityType code: " + code);
    }
}
