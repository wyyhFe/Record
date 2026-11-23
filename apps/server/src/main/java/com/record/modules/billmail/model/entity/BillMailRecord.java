package com.record.modules.billmail.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 账单邮件导入记录实体（biz_bill_mail_record）。
 * status 取值（VARCHAR，避免枚举映射歧义）：PENDING_CODE / IMPORTED / FAILED / DISMISSED。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_bill_mail_record")
@Schema(description = "账单邮件导入记录实体")
public class BillMailRecord extends BaseEntity {

    public static final String STATUS_PENDING_CODE = "PENDING_CODE";
    public static final String STATUS_IMPORTED = "IMPORTED";
    public static final String STATUS_FAILED = "FAILED";
    public static final String STATUS_DISMISSED = "DISMISSED";

    @TableId
    @Schema(description = "记录 ID")
    private Long id;

    @Schema(description = "所属用户 ID", example = "10001")
    private Long userId;

    @Schema(description = "邮件 Message-ID（同用户去重键）")
    private String messageId;

    @Schema(description = "邮件主题")
    private String subject;

    @Schema(description = "发件人地址")
    private String fromAddr;

    @Schema(description = "zip 附件原始文件名")
    private String attachmentName;

    @Schema(description = "账单起始日期（从附件名解析）")
    private LocalDate periodStart;

    @Schema(description = "账单截止日期（从附件名解析）")
    private LocalDate periodEnd;

    @Schema(description = "zip 落盘相对路径（storage-dir 下）")
    private String zipPath;

    @Schema(description = "状态：PENDING_CODE 待填解压码 / IMPORTED 已导入 / FAILED 导入失败 / DISMISSED 已忽略")
    private String status;

    @Schema(description = "成功导入条数")
    private Integer importedCount;

    @Schema(description = "最近一次导入失败原因")
    private String errorMessage;

    @Schema(description = "邮件接收时间")
    private LocalDateTime receivedAt;
}
