package com.record.modules.billmail.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 账单邮件导入记录 VO。
 */
@Data
@Builder
@Schema(description = "账单邮件导入记录 VO")
public class BillMailRecordVO {

    @Schema(description = "记录 ID")
    private Long id;

    @Schema(description = "邮件主题")
    private String subject;

    @Schema(description = "发件人地址")
    private String fromAddr;

    @Schema(description = "zip 附件原始文件名")
    private String attachmentName;

    @Schema(description = "账单起始日期")
    private LocalDate periodStart;

    @Schema(description = "账单截止日期")
    private LocalDate periodEnd;

    @Schema(description = "状态：PENDING_CODE / IMPORTED / FAILED / DISMISSED")
    private String status;

    @Schema(description = "成功导入条数")
    private Integer importedCount;

    @Schema(description = "最近一次失败原因")
    private String errorMessage;

    @Schema(description = "邮件接收时间")
    private LocalDateTime receivedAt;

    @Schema(description = "zip 文件是否还在磁盘上（可发起导入）")
    private Boolean zipAvailable;
}
