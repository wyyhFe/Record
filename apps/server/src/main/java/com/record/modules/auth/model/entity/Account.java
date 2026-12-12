package com.record.modules.auth.model.entity;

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
 * 账号实体（sys_account）：纯档案 + 登录密码属性。
 * 平台身份在 sys_identity_binding，登录标识在 sys_credential。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_account")
@Schema(description = "账号实体")
public class Account extends BaseEntity {

    @TableId
    @Schema(description = "账号 ID", example = "10001")
    private Long id;

    @Schema(description = "昵称", example = "wyh")
    private String nickname;

    @Schema(description = "头像路径", example = "avatar/20260321/demo.jpg")
    private String avatarPath;

    @Schema(description = "性别", example = "1")
    private GenderType gender;

    @Schema(description = "生日", example = "2004-02-11")
    private LocalDate birthday;

    @Schema(description = "个性签名", example = "把生活认真记录下来")
    private String signature;

    @Schema(description = "登录密码哈希（BCrypt）；NULL=未设置密码（仅第三方登录）")
    private String passwordHash;

    @Schema(description = "状态", example = "1")
    private CommonStatus status;

    @Schema(description = "业务时区（打卡/那年今日/提醒日期口径）", example = "Asia/Shanghai")
    private String timezone;

    @Schema(description = "最近一次客户端展示时区（登录时探测更新）", example = "Asia/Shanghai")
    private String displayTz;

    @Schema(description = "若已被合并，指向目标账号 ID；否则为 null")
    private Long mergedIntoAccountId;

    @Schema(description = "是否系统管理员：1=管理员（全菜单+系统管理），0=普通用户（按 sys_account_menu 分配菜单）")
    private Boolean isAdmin;
}
