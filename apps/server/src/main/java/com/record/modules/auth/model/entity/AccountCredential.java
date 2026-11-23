package com.record.modules.auth.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.CredentialType;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 登录凭证实体（sys_credential）：一个登录标识一行。
 * 密码不是凭证（在 sys_account.password_hash），本表只描述"用什么标识找到账号"。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_credential")
@Schema(description = "账号登录凭证实体")
public class AccountCredential extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "账号 ID")
    private Long accountId;

    @Schema(description = "凭证类型", example = "1")
    private CredentialType credentialType;

    @Schema(description = "标识值（手机号/邮箱/用户名，规范化存储）", example = "13800138000")
    private String identifier;

    @Schema(description = "绑定时间")
    private LocalDateTime boundAt;

    @Schema(description = "状态", example = "1")
    private CommonStatus status;
}
