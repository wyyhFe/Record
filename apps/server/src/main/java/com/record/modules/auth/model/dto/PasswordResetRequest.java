package com.record.modules.auth.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 重置密码请求（02-认证契约 §6）。
 * resetToken 由 OAuth 回调一次性下发（Redis 10 分钟），重置成功后全部会话被踢出。
 */
@Data
@Schema(description = "重置密码请求")
public class PasswordResetRequest {

    @Schema(description = "resetToken（OAuth 回调 302 query 携带）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "resetToken 不能为空")
    private String resetToken;

    @Schema(description = "新密码（8-32 位，须包含字母和数字）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "新密码不能为空")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)\\S{8,32}$", message = "密码须为 8-32 位且同时包含字母和数字")
    private String newPassword;
}
