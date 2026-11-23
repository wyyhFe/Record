package com.record.modules.auth.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 发起找回密码请求（02-认证契约 §6）。
 * 无验证码基建（D8）：校验"手机号 + 第三方身份归属"代替验证码。
 */
@Data
@Schema(description = "找回密码发起请求")
public class PasswordForgotRequest {

    @Schema(description = "手机号", requiredMode = Schema.RequiredMode.REQUIRED, example = "13800138000")
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
    private String phone;

    @Schema(description = "用于校验的第三方平台（GITHUB / GOOGLE，取 forgot-options 返回项之一）",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "GITHUB")
    @NotBlank(message = "provider 不能为空")
    private String provider;
}
