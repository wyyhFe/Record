package com.record.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.MenuType;
import com.record.modules.system.mapper.MenuMapper;
import com.record.modules.system.mapper.RoleMenuMapper;
import com.record.modules.system.model.entity.Menu;
import com.record.modules.system.model.entity.RoleMenu;
import com.record.modules.system.model.vo.AsyncRouteVO;
import com.record.modules.system.service.MenuService;
import com.record.modules.system.service.RoleService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 菜单服务实现。
 *
 * <p>路由可见性以 {@code sys_role_menu} 为准（admin 角色直通全部）；
 * {@code meta.roles} 仅作为历史数据保留，不再参与过滤——否则新建角色永远看不到菜单。</p>
 */
@Service
public class MenuServiceImpl implements MenuService {

    private static final String ADMIN_ROLE = "admin";

    private final MenuMapper menuMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final RoleService roleService;

    public MenuServiceImpl(MenuMapper menuMapper, RoleMenuMapper roleMenuMapper, RoleService roleService) {
        this.menuMapper = menuMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.roleService = roleService;
    }

    @Override
    public List<AsyncRouteVO> getAsyncRoutesByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<String> roleNames = roleService.getRoleNamesByAccountId(userId);
        if (roleNames.isEmpty()) {
            return List.of();
        }

        List<Menu> allRouteMenus = menuMapper.selectList(
                new LambdaQueryWrapper<Menu>()
                        .eq(Menu::getStatus, CommonStatus.ENABLED)
                        .ne(Menu::getMenuType, MenuType.BUTTON)
                        .orderByAsc(Menu::getId));

        List<Menu> visibleMenus;
        if (roleNames.contains(ADMIN_ROLE)) {
            // 管理员：管理台菜单 + C 端菜单都下发（前端按 meta.layout 分壳层展示），
            // 这样管理员可在两种排版间切换。
            visibleMenus = allRouteMenus;
        } else {
            List<Long> roleIds = roleService.getRoleIdsByAccountId(userId);
            if (roleIds.isEmpty()) {
                return List.of();
            }
            Set<Long> menuIds = roleMenuMapper.selectList(
                            new LambdaQueryWrapper<RoleMenu>().in(RoleMenu::getRoleId, roleIds))
                    .stream().map(RoleMenu::getMenuId).collect(Collectors.toSet());
            visibleMenus = new ArrayList<>();
            if (!menuIds.isEmpty()) {
                Map<Long, Menu> byId = allRouteMenus.stream()
                        .collect(Collectors.toMap(Menu::getId, m -> m, (a, b) -> a));
                Set<Long> withAncestors = new HashSet<>();
                for (Long menuId : menuIds) {
                    Menu current = byId.get(menuId);
                    int guard = 0;
                    while (current != null && guard++ < 16 && withAncestors.add(current.getId())) {
                        current = current.getParentId() == null ? null : byId.get(current.getParentId());
                    }
                }
                visibleMenus = allRouteMenus.stream()
                        .filter(m -> withAncestors.contains(m.getId()))
                        .collect(Collectors.toList());
            }
        }
        return buildRouteTree(visibleMenus, null);
    }

    @Override
    public List<Menu> listAllEnabled() {
        return menuMapper.selectList(
                new LambdaQueryWrapper<Menu>()
                        .eq(Menu::getStatus, CommonStatus.ENABLED)
                        .orderByAsc(Menu::getId));
    }

    @Override
    public Menu saveOrUpdateMenu(Menu menu) {
        if (menu.getId() == null) {
            menuMapper.insert(menu);
        } else {
            menuMapper.updateById(menu);
        }
        return menu;
    }

    @Override
    public void deleteMenu(Long menuId) {
        // 先删角色关联，避免外键约束报错；子菜单需先由调用方处理
        roleMenuMapper.delete(new LambdaQueryWrapper<RoleMenu>().eq(RoleMenu::getMenuId, menuId));
        menuMapper.deleteById(menuId);
    }

    // ============ 辅助方法，安全地从 Map 中获取值 ============

    private String getString(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private Integer getInteger(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Integer) {
            return (Integer) value;
        } else if (value instanceof Long) {
            return ((Long) value).intValue();
        } else if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return null;
    }

    private Boolean getBoolean(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        } else if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        } else if (value instanceof Integer) {
            return ((Integer) value) == 1;
        }
        return null;
    }

    private List<String> getStringList(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof List<?> list) {
            return list.stream().filter(Objects::nonNull).map(Object::toString).collect(Collectors.toList());
        } else if (value instanceof String str) {
            if (str.startsWith("[")) {
                try {
                    return new com.fasterxml.jackson.databind.ObjectMapper()
                            .readValue(str, new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {});
                } catch (Exception e) {
                    return Arrays.asList(str.split(","));
                }
            }
            return Arrays.asList(str.split(","));
        }
        return null;
    }

    /**
     * 将扁平菜单列表构建成树形路由结构；目录下没有任何可见子项时整枝剪掉。
     */
    private List<AsyncRouteVO> buildRouteTree(List<Menu> menus, Long parentId) {
        List<Menu> siblings = menus.stream()
                .filter(m -> Objects.equals(m.getParentId(), parentId))
                .sorted(Comparator.comparingInt(Menu::getRank).thenComparing(Menu::getId))
                .collect(Collectors.toList());

        List<AsyncRouteVO> routes = new ArrayList<>();
        for (Menu menu : siblings) {
            boolean directory = MenuType.DIRECTORY == menu.getMenuType();
            AsyncRouteVO.AsyncRouteVOBuilder builder = AsyncRouteVO.builder()
                    .path(menu.getPath())
                    .name(menu.getName());

            if (!directory && menu.getComponent() != null) {
                builder.component(menu.getComponent());
            }
            if (menu.getRedirect() != null) {
                builder.redirect(menu.getRedirect());
            }

            Map<String, Object> metaMap = menu.getMeta();
            AsyncRouteVO.MetaVO.MetaVOBuilder metaBuilder = AsyncRouteVO.MetaVO.builder();
            if (metaMap != null) {
                metaBuilder.title(getString(metaMap, "title"));
                metaBuilder.icon(getString(metaMap, "icon"));
                metaBuilder.rank(getInteger(metaMap, "rank"));
                metaBuilder.showLink(getBoolean(metaMap, "showLink"));
                metaBuilder.showParent(getBoolean(metaMap, "showParent"));
                metaBuilder.keepAlive(getBoolean(metaMap, "keepAlive"));
                metaBuilder.frameSrc(getString(metaMap, "frameSrc"));
                metaBuilder.frameLoading(getBoolean(metaMap, "frameLoading"));
                metaBuilder.hiddenTag(getBoolean(metaMap, "hiddenTag"));
                metaBuilder.activePath(getString(metaMap, "activePath"));
                metaBuilder.auths(getStringList(metaMap, "auths"));
                metaBuilder.layout(getString(metaMap, "layout"));
            }
            // 注意：不再下发 meta.roles。前端以服务端过滤结果为准，
            // 否则新建角色（meta.roles 未列出）会被前端二次过滤掉。
            AsyncRouteVO.MetaVO meta = metaBuilder.build();
            if (meta.getTitle() == null && menu.getTitle() != null) {
                metaBuilder.title(menu.getTitle());
                meta = metaBuilder.build();
            }
            builder.meta(meta);

            List<AsyncRouteVO> children = buildRouteTree(menus, menu.getId());
            if (!children.isEmpty()) {
                builder.children(children);
            } else if (directory) {
                // 空目录不返回
                continue;
            }
            routes.add(builder.build());
        }
        return routes;
    }
}