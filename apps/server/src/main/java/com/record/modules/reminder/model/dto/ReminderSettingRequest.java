package com.record.modules.reminder.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 保存提醒设置时使用的请求体（四类计划开关，落 biz_reminder_plan）。
 * 固定时点：日记 22:00 / 记账日报 20:30 / 记账月报 每月末 21:00 / 纪念日 08:05。
 */
@Data
@Schema(description = "提醒设置请求体")
public class ReminderSettingRequest {

    @Schema(description = "是否启用日记提醒", example = "true")
    private Boolean diaryReminderEnabled;

    @Schema(description = "是否启用每日记账提醒", example = "true")
    private Boolean ledgerDailyReminderEnabled;

    @Schema(description = "是否启用记账月报提醒", example = "false")
    private Boolean ledgerMonthlyReminderEnabled;

    @Schema(description = "是否启用纪念日提醒", example = "true")
    private Boolean memorialReminderEnabled;
}
