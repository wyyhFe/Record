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
    /** 记账标签。记账功能已下线，保留常量仅用于历史数据（biz_user_tag / biz_tag_template 存量行）反序列化。 */
    @Deprecated
    LEDGER(2);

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
