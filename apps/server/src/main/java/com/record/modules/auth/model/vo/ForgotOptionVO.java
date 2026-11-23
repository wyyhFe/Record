package com.record.modules.auth.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 找回密码可用校验方式（02-认证契约 §6）。
 * 只返回与手机号同账号的第三方绑定，不暴露账号是否注册（安全边界）。
 */
@Data
@Builder
@Schema(description = "找回密码可用校验方式")
public class ForgotOptionVO {

    @Schema(description = "第三方平台标识", example = "GITHUB")
    private String provider;

    @Schema(description = "展示名", example = "GitHub")
    private String label;
}
