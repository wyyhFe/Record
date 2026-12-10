package com.record.modules.system.service;

import com.record.modules.system.model.entity.Role;
import com.record.modules.system.model.entity.UserRole;

import java.util.List;

/**
 * 角色服务（账号模型重构后全部以 accountId 为主语，sys_user_role.account_id）。
 */
public interface RoleService {

    /**
     * 获取账号角色名列表。
     */
    List<String> getRoleNamesByAccountId(Long accountId);

    /**
     * 获取账号角色 ID 列表。
     */
    List<Long> getRoleIdsByAccountId(Long accountId);

    /**
     * 获取账号按钮权限码列表（menu_type=BUTTON 的菜单 name）。
     * admin 角色返回通配符 {@code *:*:*}。
     */
    List<String> getPermissionCodesByAccountId(Long accountId);

    /**
     * 获取账号角色关联记录。
     */
    List<UserRole> getAccountRoles(Long accountId);

    /**
     * 获取所有角色。
     */
    List<Role> listAll();

    /**
     * 保存或更新角色。
     */
    Role saveOrUpdateRole(Role role);

    /**
     * 分配角色菜单权限。
     */
    void assignMenus(Long roleId, List<Long> menuIds);

    /**
     * 删除角色。
     */
    void deleteRole(Long roleId);

    /**
     * 获取角色已分配的菜单 ID 列表。
     */
    List<Long> getMenuIdsByRoleId(Long roleId);

    /**
     * 分配账号角色（全量替换）。
     */
    void assignAccountRoles(Long accountId, List<Long> roleIds);
}
