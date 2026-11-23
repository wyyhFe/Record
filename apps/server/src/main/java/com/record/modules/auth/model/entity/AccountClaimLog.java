package com.record.modules.auth.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 幽灵账号收养审计实体（sys_account_claim_log）。
 * OAuth 先行登录产生的空账号被正式账号认领时记录（D9 收养规则）。
 * 该表只有 created_at，无更新审计列，不继承 BaseEntity。
 */
@Data
@TableName("sys_account_claim_log")
@Schema(description = "幽灵账号收养审计实体")
public class AccountClaimLog {

    @TableId
    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "被收养的幽灵账号 ID（收养后置 MERGED）")
    private Long orphanAccountId;

    @Schema(description = "认领方账号 ID")
    private Long targetAccountId;

    @Schema(description = "收养的第三方平台：GITHUB / GOOGLE")
    private String provider;

    @Schema(description = "收养的第三方平台用户 ID")
    private String providerUserId;

    @Schema(description = "收养时间")
    private LocalDateTime claimedAt;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;
}
