package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 勋章类别（biz_achievement_medal.category）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum MedalCategory implements CodeEnum {
    /** 连续打卡（condition_value = 连续天数）。 */
    STREAK(1),
    /** 累计总量（condition_value = 累计次数）。 */
    TOTAL(2),
    /** 时间维度（condition_value = 时间量，如坚持月数）。 */
    TIME(3),
    /** 特殊成就（运营手动授予 / 事件触发）。 */
    SPECIAL(4);

    @EnumValue
    @JsonValue
    private final int code;

    MedalCategory(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static MedalCategory fromCode(int code) {
        for (MedalCategory value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown MedalCategory code: " + code);
    }
}
