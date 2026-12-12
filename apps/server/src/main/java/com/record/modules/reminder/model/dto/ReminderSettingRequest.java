package com.record.modules.reminder.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 保存提醒设置时使用的请求体（计划开关，落 biz_reminder_plan）。
 * 固定时点：日记 22:00 / 纪念日 08:05。
 */
@Data
@Schema(description = "提醒设置请求体")
public class ReminderSettingRequest {

    @Schema(description = "是否启用日记提醒", example = "true")
    private Boolean diaryReminderEnabled;

    @Schema(description = "是否启用纪念日提醒", example = "true")
    private Boolean memorialReminderEnabled;
}
