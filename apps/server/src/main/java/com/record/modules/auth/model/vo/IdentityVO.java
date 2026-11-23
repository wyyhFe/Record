package com.record.modules.auth.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 第三方身份绑定项（02-认证契约 §7 GET /auth/identities）。
 */
@Data
@Builder
@Schema(description = "第三方身份绑定项")
public class IdentityVO {

    @Schema(description = "绑定记录 ID（sys_identity_binding.id，管理端解绑用）", example = "1")
    private Long id;

    @Schema(description = "第三方平台标识", example = "GITHUB")
    private String provider;

    @Schema(description = "第三方平台用户 ID（脱敏后返回）", example = "1234567")
    private String providerUserId;

    @Schema(description = "第三方平台昵称快照")
    private String nickname;

    @Schema(description = "第三方平台头像快照")
    private String avatarUrl;

    @Schema(description = "绑定时间")
    private LocalDateTime boundAt;
}
