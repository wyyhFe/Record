package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 记账标签类型（biz_user_tag / biz_tag_template 历史字段 ledger_type）。
 *
 * <p>记账功能已下线，本枚举仅为兼容历史数据反序列化而保留；新标签不再写入 ledger_type。</p>
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
@Deprecated
public enum LedgerTagType implements CodeEnum {
    /** 支出。 */
    EXPENSE(1),
    /** 收入。 */
    INCOME(2);

    @EnumValue
    @JsonValue
    private final int code;

    LedgerTagType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static LedgerTagType fromCode(int code) {
        for (LedgerTagType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown LedgerTagType code: " + code);
    }
}
