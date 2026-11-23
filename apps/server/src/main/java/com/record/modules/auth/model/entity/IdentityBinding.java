package com.record.modules.auth.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.CommonStatus;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 第三方身份绑定实体（sys_identity_binding）。
 * OAuth 登录/绑定共用；同平台每账号一处绑定（uk_account_provider），
 * 一个第三方身份全局唯一（uk_provider_user）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_identity_binding")
@Schema(description = "账号第三方身份绑定实体")
public class IdentityBinding extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "账号 ID")
    private Long accountId;

    @Schema(description = "第三方平台（GITHUB / GOOGLE，外部稳定契约）", example = "GITHUB")
    private String provider;

    @Schema(description = "第三方平台用户唯一 ID")
    private String providerUserId;

    @Schema(description = "绑定时第三方平台昵称快照")
    private String nickname;

    @Schema(description = "绑定时第三方平台头像快照")
    private String avatarUrl;

    @Schema(description = "绑定时间")
    private LocalDateTime boundAt;

    @Schema(description = "状态", example = "1")
    private CommonStatus status;
}
