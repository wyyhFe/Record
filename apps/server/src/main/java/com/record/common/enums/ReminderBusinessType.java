package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 提醒业务类型（biz_reminder_plan.business_type）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum ReminderBusinessType implements CodeEnum {
    /** 每日日记提醒。 */
    DIARY_DAILY(1),
    /** 每日记账提醒。 */
    LEDGER_DAILY(2),
    /** 每月账单报告。 */
    LEDGER_MONTHLY(3),
    /** 纪念日提醒。 */
    MEMORIAL_DAY(4),
    /** 小米账单邮件导入（bill-mail 监听通知）。 */
    BILL_MAIL(5);

    @EnumValue
    @JsonValue
    private final int code;

    ReminderBusinessType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static ReminderBusinessType fromCode(int code) {
        for (ReminderBusinessType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown ReminderBusinessType code: " + code);
    }
}
