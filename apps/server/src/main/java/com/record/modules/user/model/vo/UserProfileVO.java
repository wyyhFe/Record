package com.record.modules.user.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.record.common.enums.GenderType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 账号资料返回对象（不含凭证与绑定信息，登录态见 /auth/me）。
 */
@Data
@Builder
@Schema(description = "账号资料返回对象")
public class UserProfileVO {

    @Schema(description = "账号 ID", example = "10001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "手机号（脱敏）", example = "138****8000")
    private String phone;

    @Schema(description = "昵称", example = "wyh")
    private String nickname;

    @Schema(description = "头像路径", example = "avatar/20260321/demo.jpg")
    private String avatarPath;

    @Schema(description = "性别", example = "FEMALE")
    private GenderType gender;

    @Schema(description = "生日", example = "2004-02-11")
    private LocalDate birthday;

    @Schema(description = "个性签名", example = "把生活认真记录下来")
    private String signature;

    @Schema(description = "日记数量", example = "23")
    private long diaryCount;

    @Schema(description = "注册时间（加入时间）", example = "2026-03-21T10:00:00")
    private LocalDateTime createdAt;
}
