package com.record.modules.system.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 账号-角色关联实体（sys_user_role）。
 */
@Data
@TableName("sys_user_role")
public class UserRole {

    @TableId
    private Long id;

    /** 账号 ID（sys_user_role.account_id，V1 起账号模型统一为 sys_account.id）。 */
    @Schema(description = "账号 ID")
    private Long accountId;

    @Schema(description = "角色 ID")
    private Long roleId;
}

