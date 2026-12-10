package com.record.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.MenuType;
import com.record.modules.system.mapper.MenuMapper;
import com.record.modules.system.mapper.RoleMenuMapper;
import com.record.modules.system.model.entity.Menu;
import com.record.modules.system.model.entity.RoleMenu;
import com.record.modules.system.model.vo.AsyncRouteVO;
import com.record.modules.system.service.RoleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("MenuServiceImpl 单元测试")
class MenuServiceImplTest {

    @Mock
    private MenuMapper menuMapper;

    @Mock
    private RoleMenuMapper roleMenuMapper;

    @Mock
    private RoleService roleService;

    @InjectMocks
    private MenuServiceImpl menuService;

    private Menu createMenu(Long id, Long parentId, String name, String path,
                            String component, MenuType menuType, Map<String, Object> meta) {
        Menu menu = new Menu();
        menu.setId(id);
        menu.setParentId(parentId);
        menu.setName(name);
        menu.setPath(path);
        menu.setComponent(component);
        menu.setMenuType(menuType);
        menu.setMeta(meta);
        menu.setStatus(CommonStatus.ENABLED);
        return menu;
    }

    private RoleMenu link(Long roleId, Long menuId) {
        RoleMenu link = new RoleMenu();
        link.setRoleId(roleId);
        link.setMenuId(menuId);
        return link;
    }

    @Nested
    @DisplayName("getAsyncRoutesByUserId 方法")
    class GetAsyncRoutesTests {

        @Test
        @DisplayName("管理员直通：构建树形路由，目录不返回 component")
        void admin_buildsTree() {
            Long userId = 1L;
            when(roleService.getRoleNamesByAccountId(userId)).thenReturn(List.of("admin"));

            Menu dir = createMenu(1L, null, "Business", "/business",
                    null, MenuType.DIRECTORY, Map.of("title", "业务管理", "rank", 10));
            Menu page = createMenu(2L, 1L, "Diary", "/business/diary",
                    "business/diary/index", MenuType.PAGE,
                    Map.of("title", "日记管理", "rank", 1, "showLink", true));

            when(menuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(dir, page));

            List<AsyncRouteVO> routes = menuService.getAsyncRoutesByUserId(userId);

            assertEquals(1, routes.size());
            AsyncRouteVO parent = routes.get(0);
            assertEquals("/business", parent.getPath());
            assertNull(parent.getComponent());
            assertNotNull(parent.getChildren());
            assertEquals(1, parent.getChildren().size());
            assertEquals("business/diary/index", parent.getChildren().get(0).getComponent());
        }

        @Test
        @DisplayName("非管理员：只返回 sys_role_menu 分配的菜单（含父级）")
        void editor_onlyAssignedMenus() {
            Long userId = 2L;
            when(roleService.getRoleNamesByAccountId(userId)).thenReturn(List.of("editor"));
            when(roleService.getRoleIdsByAccountId(userId)).thenReturn(List.of(2L));

            Menu dir = createMenu(1L, null, "DiaryDir", "/diary",
                    null, MenuType.DIRECTORY, Map.of("title", "日记管理", "rank", 10));
            Menu page = createMenu(2L, 1L, "DiaryList", "/diary/list",
                    "business/diary/index", MenuType.PAGE, Map.of("title", "日记列表"));
            Menu hidden = createMenu(3L, null, "System", "/system",
                    null, MenuType.DIRECTORY, Map.of("title", "系统管理"));

            when(menuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(dir, page, hidden));
            when(roleMenuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(link(2L, 2L)));

            List<AsyncRouteVO> routes = menuService.getAsyncRoutesByUserId(userId);

            assertEquals(1, routes.size());
            assertEquals("/diary", routes.get(0).getPath());
            assertEquals(1, routes.get(0).getChildren().size());
        }

        @Test
        @DisplayName("非管理员：没有角色菜单时返回空")
        void editor_withoutAssignments_returnsEmpty() {
            Long userId = 2L;
            when(roleService.getRoleNamesByAccountId(userId)).thenReturn(List.of("editor"));
            when(roleService.getRoleIdsByAccountId(userId)).thenReturn(List.of());

            Menu page = createMenu(1L, null, "Diary", "/diary",
                    "business/diary/index", MenuType.PAGE, Map.of("title", "日记管理"));
            when(menuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(page));

            assertTrue(menuService.getAsyncRoutesByUserId(userId).isEmpty());
        }

        @Test
        @DisplayName("meta 为空时仍正常返回")
        void nullMeta_handledGracefully() {
            Long userId = 1L;
            when(roleService.getRoleNamesByAccountId(userId)).thenReturn(List.of("admin"));

            Menu page = createMenu(1L, null, "Test", "/test",
                    "test/index", MenuType.PAGE, null);
            when(menuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(page));

            List<AsyncRouteVO> routes = menuService.getAsyncRoutesByUserId(userId);

            assertEquals(1, routes.size());
            assertNull(routes.get(0).getMeta().getTitle());
        }

        @Test
        @DisplayName("多级嵌套目录正确构建")
        void nestedDirectories_builtCorrectly() {
            Long userId = 1L;
            when(roleService.getRoleNamesByAccountId(userId)).thenReturn(List.of("admin"));

            Menu root = createMenu(1L, null, "System", "/system",
                    null, MenuType.DIRECTORY, Map.of("title", "系统管理"));
            Menu sub = createMenu(2L, 1L, "UserManage", "/system/user",
                    "system/user/index", MenuType.PAGE, Map.of("title", "用户管理"));

            when(menuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(root, sub));

            List<AsyncRouteVO> routes = menuService.getAsyncRoutesByUserId(userId);

            assertEquals(1, routes.size());
            assertEquals(1, routes.get(0).getChildren().size());
            assertEquals("/system/user", routes.get(0).getChildren().get(0).getPath());
        }
    }

    @Nested
    @DisplayName("listAllEnabled 方法")
    class ListAllEnabledTests {

        @Test
        @DisplayName("返回所有启用菜单")
        void listAllEnabled_returnsAll() {
            Menu menu = createMenu(1L, null, "Home", "/",
                    "dashboard/index", MenuType.PAGE, Map.of("title", "首页"));
            when(menuMapper.selectList(any(LambdaQueryWrapper.class)))
                    .thenReturn(List.of(menu));

            List<Menu> result = menuService.listAllEnabled();

            assertEquals(1, result.size());
        }
    }
}