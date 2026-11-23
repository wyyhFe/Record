package com.record.modules.auth.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 修改密码请求（02-认证契约 §5）。
 * OAuth-only 账号（未设密码）首次设置密码时 oldPassword 传空串跳过旧密码校验。
 */
@Data
@Schema(description = "修改密码请求")
public class ChangePasswordRequest {

    @Schema(description = "旧密码；未设置过密码的账号传空串", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    private String oldPassword;

    @Schema(description = "新密码（8-32 位，须包含字母和数字）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "新密码不能为空")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)\\S{8,32}$", message = "密码须为 8-32 位且同时包含字母和数字")
    private String newPassword;
}
