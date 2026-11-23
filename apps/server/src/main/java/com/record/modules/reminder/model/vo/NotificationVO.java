package com.record.modules.reminder.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 站内通知返回对象（源 biz_notification，H5 消息中心列表）。
 */
@Data
@Builder
@Schema(description = "站内通知返回对象")
public class NotificationVO {

    @Schema(description = "通知 ID", example = "1")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "业务类型：1=DIARY_DAILY 2=LEDGER_DAILY 3=LEDGER_MONTHLY 4=MEMORIAL_DAY", example = "1")
    private Integer businessType;

    @Schema(description = "业务日期（业务时区口径）", example = "2026-11-07")
    private LocalDate businessDate;

    @Schema(description = "目标业务 ID（0=无关联实体）", example = "0")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long targetId;

    @Schema(description = "通知标题")
    private String title;

    @Schema(description = "通知内容")
    private String content;

    @Schema(description = "是否已读", example = "false")
    private Boolean readFlag;

    @Schema(description = "创建时间", example = "2026-11-07T22:00:00")
    private LocalDateTime createdAt;
}
