package com.record.modules.reminder.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.DeliveryStatus;
import com.record.common.enums.NotificationChannel;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 通知通道投递实体（biz_notification_delivery）：一条通知 × 一种通道 = 一行。
 * 发送日志由本表承担（替代旧 biz_reminder_log）；一期只投递 INBOX 站内信。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_notification_delivery")
@Schema(description = "通知通道投递实体")
public class NotificationDelivery extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "通知 ID", example = "1")
    private Long notificationId;

    @Schema(description = "发送通道：1=INBOX 2=EMAIL 3=APP_PUSH")
    private NotificationChannel channel;

    @Schema(description = "投递状态：1=PENDING 2=SUCCESS 3=FAILED")
    private DeliveryStatus status;

    @Schema(description = "尝试次数", example = "1")
    private Integer attemptCount;

    @Schema(description = "最近一次失败原因")
    private String lastError;

    @Schema(description = "成功投递时间")
    private LocalDateTime sentAt;
}
