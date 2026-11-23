package com.record.modules.reminder.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.ReminderBusinessType;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 提醒计划实体：某账号对某类业务（或某纪念日）的提醒开关（biz_reminder_plan）。
 * targetId=0 表示该类业务的全局计划；纪念日可按 targetId 建独立计划。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_reminder_plan")
@Schema(description = "提醒计划实体")
public class ReminderPlan extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "所属账号 ID", example = "10001")
    private Long accountId;

    @Schema(description = "业务类型：1=DIARY_DAILY 2=LEDGER_DAILY 3=LEDGER_MONTHLY 4=MEMORIAL_DAY")
    private ReminderBusinessType businessType;

    @Schema(description = "目标业务 ID（0=该类业务全局计划；纪念日提醒填纪念日 ID）", example = "0")
    private Long targetId;

    @Schema(description = "是否启用", example = "true")
    private Boolean enabled;
}
