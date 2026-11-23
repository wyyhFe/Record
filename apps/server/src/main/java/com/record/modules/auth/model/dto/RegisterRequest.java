package com.record.modules.auth.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * H5 普通用户注册请求（02-认证契约 §4）。
 * 注册成功即登录（直接返回双 token）；默认角色 = user（D6：不再有"注册即管理员"）。
 */
@Data
@Schema(description = "H5 注册请求")
public class RegisterRequest {

    @Schema(description = "手机号", requiredMode = Schema.RequiredMode.REQUIRED, example = "13800138000")
    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
    private String phone;

    @Schema(description = "密码（8-32 位，须包含字母和数字）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "密码不能为空")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)\\S{8,32}$", message = "密码须为 8-32 位且同时包含字母和数字")
    private String password;

    @Schema(description = "昵称（不传则取手机号脱敏形式）", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
    @Size(max = 64, message = "昵称最长 64 字符")
    private String nickname;
}
