package com.record.modules.reminder.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 返回给前端的提醒设置对象（四类计划开关，源 biz_reminder_plan）。
 */
@Data
@Builder
@Schema(description = "提醒设置返回对象")
public class ReminderSettingVO {

    @Schema(description = "是否启用日记提醒", example = "true")
    private Boolean diaryReminderEnabled;

    @Schema(description = "是否启用每日记账提醒", example = "true")
    private Boolean ledgerDailyReminderEnabled;

    @Schema(description = "是否启用记账月报提醒", example = "false")
    private Boolean ledgerMonthlyReminderEnabled;

    @Schema(description = "是否启用纪念日提醒", example = "true")
    private Boolean memorialReminderEnabled;
}
