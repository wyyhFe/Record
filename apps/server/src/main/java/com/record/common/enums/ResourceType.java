package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 回收站资源类型。
 * 按实际业务收窄为 DIARY（记账已下线，LEDGER_ENTRY 仅保留用于历史回收站行反序列化）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum ResourceType implements CodeEnum {
    /** 日记。 */
    DIARY(1),
    /** 记账流水。记账功能已下线，保留常量仅用于历史数据（biz_recycle_bin 存量行）反序列化。 */
    @Deprecated
    LEDGER_ENTRY(2);

    @EnumValue
    @JsonValue
    private final int code;

    ResourceType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static ResourceType fromCode(int code) {
        for (ResourceType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown ResourceType code: " + code);
    }
}
