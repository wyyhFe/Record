package com.record.modules.auth.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 认证令牌响应 v2（02-认证契约 §3）。
 * v2 变化：userId → accountId；删除 openid（微信退出，D6）；expiresIn 单位秒（14400 = 240 分钟）。
 */
@Data
@Builder
@Schema(description = "认证令牌响应")
public class AuthTokenVO {

    @Schema(description = "账号 ID（字符串防 JS 精度丢失）", example = "10001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long accountId;

    @Schema(description = "昵称", example = "wyh")
    private String nickname;

    @Schema(description = "头像路径")
    private String avatarPath;

    @Schema(description = "访问令牌（JWT，240 分钟）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String accessToken;

    @Schema(description = "刷新令牌（30 天，轮换）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String refreshToken;

    @Schema(description = "accessToken 有效秒数", example = "14400")
    private Long expiresIn;

    @Schema(description = "角色名列表", example = "[\"user\"]")
    private List<String> roles;

    @Schema(description = "按钮级权限码列表；admin 角色为 [\"*:*:*\"]", example = "[\"diary:delete\"]")
    private List<String> permissions;

    @Schema(description = "是否已设置密码（OAuth-only 账号 false）", example = "true")
    private Boolean hasPassword;

    @Schema(description = "是否要求修改密码（管理员初始密码场景）", example = "false")
    private Boolean requirePasswordChange;
}
