package com.record.modules.system.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 账号-菜单关联实体（sys_account_menu）。
 * 普通用户进后台时可见的管理台菜单按此表逐账号分配；管理员不需要行（直通全部）。
 */
@Data
@TableName("sys_account_menu")
public class AccountMenu {

    @TableId
    private Long id;

    /** 账号 ID（sys_account.id）。 */
    private Long accountId;

    /** 菜单 ID（sys_menu.id）。 */
    private Long menuId;
}
