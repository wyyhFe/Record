package com.record.modules.billmail.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 保存账单邮箱监听配置请求体。
 * 创建时 authCode 必填；更新时留空表示沿用原授权码。
 */
@Data
@Schema(description = "保存账单邮箱监听配置请求体")
public class BillMailConfigRequest {

    @Schema(description = "监听的邮箱地址（QQ 邮箱）", requiredMode = Schema.RequiredMode.REQUIRED, example = "xxx@qq.com")
    @NotBlank
    @Email
    private String email;

    @Schema(description = "IMAP 授权码（QQ 邮箱设置-账户-开启 IMAP 后生成；更新时留空表示沿用原授权码）",
            requiredMode = Schema.RequiredMode.REQUIRED, example = "abcdefghijklmnop")
    private String authCode;

    @Schema(description = "监听开关，默认 true")
    private Boolean enabled;
}
