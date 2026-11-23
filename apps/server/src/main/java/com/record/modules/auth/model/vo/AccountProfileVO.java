package com.record.modules.auth.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 当前账号资料（02-认证契约 §9 GET /auth/me）。
 */
@Data
@Schema(description = "当前账号资料")
public class AccountProfileVO {

    @Schema(description = "账号 ID（字符串防 JS 精度丢失）", example = "10001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long accountId;

    @Schema(description = "昵称", example = "wyh")
    private String nickname;

    @Schema(description = "头像路径")
    private String avatarPath;

    @Schema(description = "性别 code：0=UNKNOWN 1=MALE 2=FEMALE", example = "0")
    private Integer gender;

    @Schema(description = "手机号（脱敏）", example = "138****8000")
    private String phone;

    @Schema(description = "第三方绑定列表")
    private List<IdentityVO> identities;

    @Schema(description = "是否已设置密码", example = "true")
    private Boolean hasPassword;

    @Schema(description = "业务时区", example = "Asia/Shanghai")
    private String timezone;
}
