package com.record.modules.billmail.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 账单邮箱监听配置实体（biz_bill_mail_config）：一人一邮箱。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_bill_mail_config")
@Schema(description = "账单邮箱监听配置实体")
public class BillMailConfig extends BaseEntity {

    @TableId
    @Schema(description = "配置 ID")
    private Long id;

    @Schema(description = "所属用户 ID", example = "10001")
    private Long userId;

    @Schema(description = "监听的邮箱地址", example = "xxx@qq.com")
    private String email;

    @Schema(description = "IMAP 授权码 AES-256-GCM 密文")
    private String authCodeCipher;

    @Schema(description = "监听开关：1 启用 / 0 停用")
    private Boolean enabled;

    @Schema(description = "上次轮询时间")
    private LocalDateTime lastCheckAt;

    @Schema(description = "上次轮询错误摘要")
    private String lastError;
}
