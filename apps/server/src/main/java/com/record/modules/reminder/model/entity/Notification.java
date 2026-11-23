package com.record.modules.reminder.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.ReminderBusinessType;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 站内通知实体（biz_notification）：提醒的业务实体，H5 消息中心直接消费；
 * 通道投递（biz_notification_delivery）只是它的副本分发。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_notification")
@Schema(description = "站内通知实体")
public class Notification extends BaseEntity {

    @TableId
    @Schema(description = "通知 ID", example = "1")
    private Long id;

    @Schema(description = "所属账号 ID", example = "10001")
    private Long accountId;

    @Schema(description = "业务类型：1=DIARY_DAILY 2=LEDGER_DAILY 3=LEDGER_MONTHLY 4=MEMORIAL_DAY")
    private ReminderBusinessType businessType;

    @Schema(description = "业务日期（业务时区口径）", example = "2026-11-07")
    private LocalDate businessDate;

    @Schema(description = "目标业务 ID（0=无关联实体）", example = "0")
    private Long targetId;

    @Schema(description = "通知标题")
    private String title;

    @Schema(description = "通知内容")
    private String content;

    @Schema(description = "是否已读", example = "false")
    private Boolean readFlag;
}
