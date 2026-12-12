package com.record.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.MenuType;
import com.record.modules.auth.mapper.AccountMapper;
import com.record.modules.auth.model.entity.Account;
import com.record.modules.system.mapper.AccountMenuMapper;
import com.record.modules.system.mapper.MenuMapper;
import com.record.modules.system.model.entity.AccountMenu;
import com.record.modules.system.model.entity.Menu;
import com.record.modules.system.model.vo.AsyncRouteVO;
import com.record.modules.system.service.MenuService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
 * <p>可见性口径（无角色表版本）：sys_account.is_admin=1 直通全部菜单；
 * 普通用户默认可见全部 C 端菜单（meta.layout=user），管理台菜单按 sys_account_menu 逐账号分配，
 * 分配集合自动补齐祖先目录。meta.roles 仅作历史数据保留，不参与过滤。</p>
 */
@Service
public class MenuServiceImpl implements MenuService {

    private final MenuMapper menuMapper;
    private final AccountMenuMapper accountMenuMapper;
    private final AccountMapper accountMapper;

    public MenuServiceImpl(MenuMapper menuMapper, AccountMenuMapper accountMenuMapper,
                           AccountMapper accountMapper) {
        this.menuMapper = menuMapper;
        this.accountMenuMapper = accountMenuMapper;
        this.accountMapper = accountMapper;
    }

    @Override
    public List<AsyncRouteVO> getAsyncRoutesByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        Account account = accountMapper.selectById(userId);
        if (account == null || (account.getStatus() != null && account.getStatus() != CommonStatus.ENABLED)) {
            return List.of();
        }

        List<Menu> allRouteMenus = menuMapper.selectList(
                new LambdaQueryWrapper<Menu>()
                        .eq(Menu::getStatus, CommonStatus.ENABLED)
                        .ne(Menu::getMenuType, MenuType.BUTTON)
                        .orderByAsc(Menu::getId));

        List<Menu> visibleMenus;
        if (Boolean.TRUE.equals(account.getIsAdmin())) {
            // 系统管理员：管理台菜单 + C 端菜单都下发（前端按 meta.layout 分壳层展示）
            visibleMenus = allRouteMenus;
        } else {
            // 普通用户：C 端菜单全量 + sys_account_menu 分配的管理台菜单（含祖先目录）
            Set<Long> assignedIds = accountMenuMapper.selectList(
                            new LambdaQueryWrapper<AccountMenu>().eq(AccountMenu::getAccountId, userId))
                    .stream().map(AccountMenu::getMenuId).collect(Collectors.toSet());
            visibleMenus = new ArrayList<>();
            if (!assignedIds.isEmpty()) {
                Map<Long, Menu> byId = allRouteMenus.stream()
                        .collect(Collectors.toMap(Menu::getId, m -> m, (a, b) -> a));
                Set<Long> withAncestors = new HashSet<>();
                for (Long menuId : assignedIds) {
                    Menu current = byId.get(menuId);
                    int guard = 0;
                    while (current != null && guard++ < 16 && withAncestors.add(current.getId())) {
                        current = current.getParentId() == null ? null : byId.get(current.getParentId());
                    }
                }
                // 只补祖先到 assigned 集合；C 端菜单另行全量并入
                Set<Long> assignedWithAncestors = withAncestors;
                visibleMenus = allRouteMenus.stream()
                        .filter(m -> assignedWithAncestors.contains(m.getId()))
                        .collect(Collectors.toList());
            }
            Set<Long> visible = visibleMenus.stream().map(Menu::getId).collect(Collectors.toSet());
            for (Menu menu : allRouteMenus) {
                if ("user".equals(metaLayout(menu)) && !visible.contains(menu.getId())) {
                    visibleMenus.add(menu);
                }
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
    @Transactional
    public void deleteMenu(Long menuId) {
        // 先删账号分配，避免外键约束报错；子菜单需先由调用方处理
        accountMenuMapper.delete(new LambdaQueryWrapper<AccountMenu>().eq(AccountMenu::getMenuId, menuId));
        menuMapper.deleteById(menuId);
    }

    @Override
    @Transactional
    public void assignAccountMenus(Long accountId, List<Long> menuIds) {
        accountMenuMapper.delete(new LambdaQueryWrapper<AccountMenu>().eq(AccountMenu::getAccountId, accountId));
        if (menuIds == null) {
            return;
        }
        for (Long menuId : menuIds.stream().filter(Objects::nonNull).distinct().collect(Collectors.toList())) {
            AccountMenu link = new AccountMenu();
            link.setAccountId(accountId);
            link.setMenuId(menuId);
            accountMenuMapper.insert(link);
        }
    }

    @Override
    public List<Long> getAssignedMenuIds(Long accountId) {
        return accountMenuMapper.selectList(
                        new LambdaQueryWrapper<AccountMenu>().eq(AccountMenu::getAccountId, accountId))
                .stream().map(AccountMenu::getMenuId).collect(Collectors.toList());
    }

    private String metaLayout(Menu menu) {
        if (menu.getMeta() == null) {
            return null;
        }
        Object value = menu.getMeta().get("layout");
        return value == null ? null : value.toString();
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
            // 注意：不下发 meta.roles。前端以服务端过滤结果为准。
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
