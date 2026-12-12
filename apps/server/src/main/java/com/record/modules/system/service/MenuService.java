package com.record.modules.system.service;

import com.record.modules.system.model.entity.Menu;
import com.record.modules.system.model.vo.AsyncRouteVO;

import java.util.List;

/**
 * 菜单服务。
 */
public interface MenuService {

    /**
     * 根据用户 ID 获取动态路由（PureAdmin 格式）。
     * userId 为 null 时仅返回无角色限制的公开菜单。
     */
    List<AsyncRouteVO> getAsyncRoutesByUserId(Long userId);

    /**
     * 获取所有启用的菜单列表（扁平）。
     */
    List<Menu> listAllEnabled();

    /**
     * 创建或更新菜单。
     */
    Menu saveOrUpdateMenu(Menu menu);

    /**
     * 删除菜单。
     */
    void deleteMenu(Long menuId);

    /**
     * 普通用户进后台的菜单分配：全量替换该账号的 sys_account_menu 关联。
     */
    void assignAccountMenus(Long accountId, List<Long> menuIds);

    /**
     * 获取账号已分配的菜单 ID 列表（sys_account_menu）。
     */
    List<Long> getAssignedMenuIds(Long accountId);
}
