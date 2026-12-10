package com.record.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.MenuType;
import com.record.modules.system.mapper.MenuMapper;
import com.record.modules.system.mapper.RoleMapper;
import com.record.modules.system.mapper.RoleMenuMapper;
import com.record.modules.system.mapper.UserRoleMapper;
import com.record.modules.system.model.entity.Menu;
import com.record.modules.system.model.entity.Role;
import com.record.modules.system.model.entity.RoleMenu;
import com.record.modules.system.model.entity.UserRole;
import com.record.modules.system.service.RoleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色服务实现（sys_user_role.account_id，账号模型重构）。
 */
@Service
public class RoleServiceImpl implements RoleService {

    /** 后台超管角色：拥有全部按钮权限。 */
    private static final String ADMIN_ROLE = "admin";
    private static final String ALL_PERMS = "*:*:*";

    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final MenuMapper menuMapper;

    public RoleServiceImpl(RoleMapper roleMapper, UserRoleMapper userRoleMapper,
                           RoleMenuMapper roleMenuMapper, MenuMapper menuMapper) {
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.menuMapper = menuMapper;
    }

    @Override
    public List<Long> getRoleIdsByAccountId(Long accountId) {
        return userRoleMapper.selectList(
                        new LambdaQueryWrapper<UserRole>().eq(UserRole::getAccountId, accountId))
                .stream().map(UserRole::getRoleId).distinct().collect(Collectors.toList());
    }

    @Override
    public List<String> getPermissionCodesByAccountId(Long accountId) {
        List<Long> roleIds = getRoleIdsByAccountId(accountId);
        if (roleIds.isEmpty()) {
            return List.of();
        }
        List<Role> roles = roleMapper.selectBatchIds(roleIds);
        if (roles.stream().anyMatch(r -> ADMIN_ROLE.equals(r.getName()))) {
            return List.of(ALL_PERMS);
        }
        List<Long> menuIds = roleMenuMapper.selectList(
                        new LambdaQueryWrapper<RoleMenu>().in(RoleMenu::getRoleId, roleIds))
                .stream().map(RoleMenu::getMenuId).distinct().collect(Collectors.toList());
        if (menuIds.isEmpty()) {
            return List.of();
        }
        List<Menu> buttons = menuMapper.selectBatchIds(menuIds).stream()
                .filter(Objects::nonNull)
                .filter(m -> MenuType.BUTTON == m.getMenuType())
                .filter(m -> m.getStatus() == null || m.getStatus() == CommonStatus.ENABLED)
                .collect(Collectors.toList());
        Set<String> codes = new LinkedHashSet<>();
        for (Menu menu : buttons) {
            // 约定：按钮菜单 name 即权限码；meta.auths 可额外声明同义码
            if (menu.getName() != null && !menu.getName().isBlank()) {
                codes.add(menu.getName());
            }
            codes.addAll(readAuths(menu));
        }
        return new ArrayList<>(codes);
    }

    private List<String> readAuths(Menu menu) {
        Map<String, Object> meta = menu.getMeta();
        if (meta == null) {
            return List.of();
        }
        Object value = meta.get("auths");
        if (value instanceof List<?> list) {
            return list.stream().filter(Objects::nonNull).map(Object::toString).collect(Collectors.toList());
        }
        if (value instanceof String str && !str.isBlank()) {
            return Arrays.stream(str.split(",")).map(String::trim)
                    .filter(s -> !s.isEmpty()).collect(Collectors.toList());
        }
        return List.of();
    }

    @Override
    public List<String> getRoleNamesByAccountId(Long accountId) {
        List<UserRole> userRoles = userRoleMapper.selectList(
                new LambdaQueryWrapper<UserRole>().eq(UserRole::getAccountId, accountId));
        if (userRoles.isEmpty()) {
            return List.of();
        }
        List<Long> roleIds = userRoles.stream().map(UserRole::getRoleId).collect(Collectors.toList());
        List<Role> roles = roleMapper.selectBatchIds(roleIds);
        return roles.stream().map(Role::getName).collect(Collectors.toList());
    }

    @Override
    public List<UserRole> getAccountRoles(Long accountId) {
        return userRoleMapper.selectList(
                new LambdaQueryWrapper<UserRole>().eq(UserRole::getAccountId, accountId));
    }

    @Override
    public List<Role> listAll() {
        return roleMapper.selectList(null);
    }

    @Override
    public Role saveOrUpdateRole(Role role) {
        if (role.getId() == null) {
            roleMapper.insert(role);
        } else {
            roleMapper.updateById(role);
        }
        return role;
    }

    @Override
    @Transactional
    public void assignMenus(Long roleId, List<Long> menuIds) {
        // 先删除旧关联
        roleMenuMapper.delete(new LambdaQueryWrapper<RoleMenu>().eq(RoleMenu::getRoleId, roleId));
        // 插入新关联
        for (Long menuId : menuIds) {
            RoleMenu rm = new RoleMenu();
            rm.setRoleId(roleId);
            rm.setMenuId(menuId);
            roleMenuMapper.insert(rm);
        }
    }

    @Override
    public void deleteRole(Long roleId) {
        // 先删除角色-菜单关联
        roleMenuMapper.delete(new LambdaQueryWrapper<RoleMenu>().eq(RoleMenu::getRoleId, roleId));
        // 再删除账号-角色关联
        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getRoleId, roleId));
        // 最后删除角色
        roleMapper.deleteById(roleId);
    }

    @Override
    public List<Long> getMenuIdsByRoleId(Long roleId) {
        List<RoleMenu> roleMenus = roleMenuMapper.selectList(
                new LambdaQueryWrapper<RoleMenu>().eq(RoleMenu::getRoleId, roleId));
        return roleMenus.stream().map(RoleMenu::getMenuId).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void assignAccountRoles(Long accountId, List<Long> roleIds) {
        // 先删除旧关联
        userRoleMapper.delete(new LambdaQueryWrapper<UserRole>().eq(UserRole::getAccountId, accountId));
        // 插入新关联
        for (Long roleId : roleIds) {
            UserRole ur = new UserRole();
            ur.setAccountId(accountId);
            ur.setRoleId(roleId);
            userRoleMapper.insert(ur);
        }
    }
}
