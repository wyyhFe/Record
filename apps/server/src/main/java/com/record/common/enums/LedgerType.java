package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 记账类型。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum LedgerType implements CodeEnum {
    /** 收入。 */
    INCOME(1),
    /** 支出。 */
    EXPENSE(2);

    @EnumValue
    @JsonValue
    private final int code;

    LedgerType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static LedgerType fromCode(int code) {
        for (LedgerType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown LedgerType code: " + code);
    }
}
