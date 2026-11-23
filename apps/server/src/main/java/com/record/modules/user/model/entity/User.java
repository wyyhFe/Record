package com.record.modules.user.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.GenderType;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/**
 * 账号档案实体（sys_account）。
 *
 * <p>账号模型 v2：登录凭证（手机号/用户名）在 sys_credential，第三方绑定在 sys_identity_binding，
 * 密码哈希作为账号属性直接挂在档案上；本实体只承载展示型档案字段。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_account")
@Schema(description = "账号实体")
public class User extends BaseEntity {

    @TableId
    @Schema(description = "账号 ID", example = "10001")
    private Long id;

    @Schema(description = "昵称", example = "wyh")
    private String nickname;

    @Schema(description = "头像路径", example = "avatar/20260321/demo.jpg")
    private String avatarPath;

    @Schema(description = "性别", example = "UNKNOWN")
    private GenderType gender;

    @Schema(description = "生日", example = "2004-02-11")
    private LocalDate birthday;

    @Schema(description = "个性签名", example = "把生活认真记录下来")
    private String signature;

    @Schema(description = "密码哈希（BCrypt），OAuth-only 账号为 null")
    private String passwordHash;

    @Schema(description = "状态", example = "ENABLED")
    private CommonStatus status;

    @Schema(description = "展示时区（IANA），默认 Asia/Shanghai", example = "Asia/Shanghai")
    private String timezone;

    @Schema(description = "备用展示时区（预留）", example = "Asia/Shanghai")
    private String displayTz;

    @Schema(description = "若已被合并，指向目标账号 ID；否则为 null")
    private Long mergedIntoAccountId;
}
