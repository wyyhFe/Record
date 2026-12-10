package com.record.modules.system.bootstrap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.MenuType;
import com.record.modules.system.mapper.MenuMapper;
import com.record.modules.system.mapper.RoleMapper;
import com.record.modules.system.mapper.RoleMenuMapper;
import com.record.modules.system.model.entity.Menu;
import com.record.modules.system.model.entity.Role;
import com.record.modules.system.model.entity.RoleMenu;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单启动期 bootstrap：让已初始化的数据库也能获得新增页面与按钮权限。
 *
 * <p>为什么不是 Flyway V2：仓库约定只保留 V1 全量基线，禁止折叠历史迁移；
 * 而 sys_menu 属于服务端自有表，按 name 幂等补齐即可，不触碰业务数据。</p>
 *
 * <p>同一后台、两套形态：</p>
 * <ul>
 *   <li>admin / editor → 管理台菜单（meta.layout 缺省 admin）；</li>
 *   <li>user → C 端菜单（meta.layout=user），只管理自己的记录。</li>
 * </ul>
 *
 * <p>只做四件事：缺失菜单/按钮按固定 ID 插入；admin 补齐全部关联；各角色按定义补齐关联；
 * 收回到期不该再给 editor 的菜单（RAG 分析）。</p>
 */
@Slf4j
@Component
public class SystemMenuBootstrap implements ApplicationRunner {

    private static final int TYPE_DIRECTORY = 1;
    private static final int TYPE_PAGE = 2;
    private static final int TYPE_BUTTON = 3;

    private final MenuMapper menuMapper;
    private final RoleMapper roleMapper;
    private final RoleMenuMapper roleMenuMapper;

    public SystemMenuBootstrap(MenuMapper menuMapper, RoleMapper roleMapper, RoleMenuMapper roleMenuMapper) {
        this.menuMapper = menuMapper;
        this.roleMapper = roleMapper;
        this.roleMenuMapper = roleMenuMapper;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            bootstrap();
        } catch (Exception e) {
            // 菜单补种失败不应阻断服务启动；页面仍可通过已有菜单访问
            log.error("[menu-bootstrap] 菜单补齐失败", e);
        }
    }

    private void bootstrap() {
        Map<String, Role> roles = loadRoles();
        Map<String, Menu> menusByName = new LinkedHashMap<>();
        Set<Long> usedIds = new HashSet<>();
        for (Menu menu : menuMapper.selectList(null)) {
            menusByName.put(menu.getName(), menu);
            usedIds.add(menu.getId());
        }

        int inserted = 0;
        for (MenuDef def : DEFINITIONS) {
            if (menusByName.containsKey(def.name())) {
                continue;
            }
            if (usedIds.contains(def.id())) {
                log.warn("[menu-bootstrap] 菜单 ID {} 已被占用，跳过 {}", def.id(), def.name());
                continue;
            }
            Menu parent = def.parentName() == null ? null : menusByName.get(def.parentName());
            if (def.parentName() != null && parent == null) {
                log.warn("[menu-bootstrap] 找不到父菜单 {}，跳过 {}", def.parentName(), def.name());
                continue;
            }
            Menu menu = new Menu();
            menu.setId(def.id());
            menu.setParentId(parent == null ? null : parent.getId());
            menu.setName(def.name());
            menu.setPath(def.path());
            menu.setComponent(def.component());
            menu.setRedirect(def.redirect());
            menu.setMenuType(toMenuType(def.type()));
            menu.setStatus(CommonStatus.ENABLED);
            menu.setMeta(metaOf(def));
            menuMapper.insert(menu);
            menusByName.put(menu.getName(), menu);
            usedIds.add(menu.getId());
            inserted++;
        }

        Set<String> links = new HashSet<>();
        for (RoleMenu link : roleMenuMapper.selectList(null)) {
            links.add(link.getRoleId() + ":" + link.getMenuId());
        }
        int linked = 0;

        // admin：管理台全部菜单（含按钮）；C 端页面不挂到管理员侧栏
        Role admin = roles.get("admin");
        if (admin != null) {
            for (Menu menu : menusByName.values()) {
                if ("user".equals(metaLayout(menu))) {
                    continue;
                }
                linked += link(links, admin.getId(), menu.getId());
            }
        }

        // 按定义补齐各角色关联（editor / user）
        for (MenuDef def : DEFINITIONS) {
            Menu menu = menusByName.get(def.name());
            if (menu == null) {
                continue;
            }
            for (String roleName : def.roles()) {
                Role role = roles.get(roleName);
                if (role != null) {
                    linked += link(links, role.getId(), menu.getId());
                }
            }
        }

        // 旧种子兼容：editor 也应能进入既有业务页面（这些菜单不在 DEFINITIONS 的 roles 里）
        Role editor = roles.get("editor");
        if (editor != null) {
            for (Menu menu : menusByName.values()) {
                if (isEditorMenu(menu.getName())) {
                    linked += link(links, editor.getId(), menu.getId());
                }
            }
            // RAG 分析仅管理员可见（旧种子给 editor 也插了行，这里按新语义收回）
            Menu rag = menusByName.get("KnowledgeRag");
            if (rag != null) {
                roleMenuMapper.delete(new LambdaQueryWrapper<RoleMenu>()
                        .eq(RoleMenu::getRoleId, editor.getId())
                        .eq(RoleMenu::getMenuId, rag.getId()));
            }
        }

        log.info("[menu-bootstrap] 完成：新增菜单 {} 个，补齐角色关联 {} 条", inserted, linked);
    }

    private Map<String, Role> loadRoles() {
        Map<String, Role> map = new HashMap<>();
        for (Role role : roleMapper.selectList(null)) {
            map.put(role.getName(), role);
        }
        return map;
    }

    private String metaLayout(Menu menu) {
        if (menu.getMeta() == null) {
            return null;
        }
        Object value = menu.getMeta().get("layout");
        return value == null ? null : value.toString();
    }

    private int link(Set<String> links, Long roleId, Long menuId) {        String key = roleId + ":" + menuId;
        if (links.contains(key)) {
            return 0;
        }
        RoleMenu link = new RoleMenu();
        link.setRoleId(roleId);
        link.setMenuId(menuId);
        roleMenuMapper.insert(link);
        links.add(key);
        return 1;
    }

    /** 既有业务菜单（非 DEFINITIONS 声明）默认归 editor 的识别规则。 */
    private boolean isEditorMenu(String menuName) {
        if (menuName == null) {
            return false;
        }
        return menuName.startsWith("Diary") || menuName.startsWith("Checkin")
                || menuName.startsWith("Memorial") || menuName.startsWith("Ledger")
                || (menuName.startsWith("Knowledge") && !"KnowledgeRag".equals(menuName));
    }

    private static MenuType toMenuType(int type) {
        return switch (type) {
            case TYPE_DIRECTORY -> MenuType.DIRECTORY;
            case TYPE_PAGE -> MenuType.PAGE;
            default -> MenuType.BUTTON;
        };
    }

    private static Map<String, Object> metaOf(MenuDef def) {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("title", def.title());
        if (def.icon() != null) {
            meta.put("icon", def.icon());
        }
        meta.put("rank", def.rank());
        meta.put("showLink", def.type() != TYPE_BUTTON);
        if (def.type() == TYPE_PAGE) {
            meta.put("showParent", true);
        }
        if (def.layout() != null) {
            meta.put("layout", def.layout());
        }
        return meta;
    }

    private record MenuDef(long id, String name, String parentName, String path, String component,
                           String redirect, String title, String icon, int type, int rank,
                           String layout, List<String> roles) {
    }

    private static MenuDef dir(long id, String name, String path, String redirect, String title,
                               String icon, int rank, String... roles) {
        return new MenuDef(id, name, null, path, null, redirect, title, icon, TYPE_DIRECTORY, rank,
                null, List.of(roles));
    }

    private static MenuDef page(long id, String name, String parent, String path, String component,
                                String title, String icon, int rank, String layout, String... roles) {
        return new MenuDef(id, name, parent, path, component, null, title, icon, TYPE_PAGE, rank,
                layout, List.of(roles));
    }

    private static MenuDef button(long id, String name, String parent, String title, int rank,
                                  String... roles) {
        return new MenuDef(id, name, parent, "#" + name, null, null, title, null, TYPE_BUTTON, rank,
                null, List.of(roles));
    }

    private static final List<MenuDef> DEFINITIONS = new ArrayList<>();

    static {
        // ===== C 端形态：普通用户自己的记录（layout=user） =====
        DEFINITIONS.add(page(100, "MeHome", null, "/me/home", "user-center/home/index",
                "今天", "ep:sunny", 1, "user", "user"));
        DEFINITIONS.add(page(101, "MeDiary", null, "/me/diary", "user-center/diary/index",
                "日记", "ep:notebook", 2, "user", "user"));
        DEFINITIONS.add(page(102, "MeLedger", null, "/me/ledger", "user-center/ledger/index",
                "记账", "ep:wallet", 3, "user", "user"));
        DEFINITIONS.add(page(103, "MeCheckin", null, "/me/checkin", "user-center/checkin/index",
                "打卡", "ep:checked", 4, "user", "user"));
        DEFINITIONS.add(page(104, "MeMemorial", null, "/me/memorial", "user-center/memorial/index",
                "纪念日", "ep:calendar", 5, "user", "user"));
        DEFINITIONS.add(page(105, "MeKnowledge", null, "/me/knowledge", "user-center/knowledge/index",
                "知识库", "ep:collection", 6, "user", "user"));
        DEFINITIONS.add(page(107, "MeAi", null, "/me/ai", "user-center/ai/index",
                "AI 助手", "ep:magic-stick", 7, "user", "user"));
        DEFINITIONS.add(page(108, "MeFootprint", null, "/me/footprint", "user-center/footprint/index",
                "足迹", "ep:location", 8, "user", "user"));
        DEFINITIONS.add(page(109, "MeNotifications", null, "/me/notifications", "user-center/notifications/index",
                "消息中心", "ep:bell", 9, "user", "user"));
        DEFINITIONS.add(page(106, "MeProfile", null, "/me/profile", "user-center/profile/index",
                "我的", "ep:user", 10, "user", "user"));

        // ===== 管理台：AI 配置 =====
        DEFINITIONS.add(dir(50, "AiDir", "/ai", "/ai/providers", "AI 配置", "ep:cpu", 15, "admin"));
        DEFINITIONS.add(page(51, "AiProviderList", "AiDir", "/ai/providers",
                "business/ai-provider/index", "模型供应商", "ep:cpu", 1, null, "admin"));

        // ===== 管理台：运营（回收站 / 标签 / 提醒与通知） =====
        DEFINITIONS.add(dir(60, "OpsDir", "/ops", "/ops/recycle", "运营", "ep:files", 16, "admin", "editor"));
        DEFINITIONS.add(page(61, "RecycleBin", "OpsDir", "/ops/recycle",
                "business/recycle/index", "回收站", "ep:delete", 1, null, "admin", "editor"));
        DEFINITIONS.add(page(62, "TagLibrary", "OpsDir", "/ops/tags",
                "business/tags/index", "标签库", "ep:price-tag", 2, null, "admin", "editor"));
        DEFINITIONS.add(page(63, "ReminderCenter", "OpsDir", "/ops/reminder",
                "business/reminder/index", "提醒与通知", "ep:bell", 3, null, "admin", "editor"));

        // ===== 管理台：系统（站点配置；System 目录来自既有种子/基线） =====
        DEFINITIONS.add(page(110, "SiteConfig", "System", "/system/config",
                "system/config/index", "站点配置", "ep:setting", 9, null, "admin"));

        // ===== 按钮权限：站点配置 =====
        DEFINITIONS.add(button(111, "config:view", "SiteConfig", "查看配置", 1, "admin"));
        DEFINITIONS.add(button(112, "config:update", "SiteConfig", "保存配置", 2, "admin"));

        // ===== 按钮权限：日记 =====
        DEFINITIONS.add(button(70, "diary:delete", "DiaryList", "删除日记", 1, "admin", "editor"));
        DEFINITIONS.add(button(74, "diary:create", "DiaryList", "新建/编辑日记", 2, "admin", "editor"));

        // ===== 按钮权限：打卡 =====
        DEFINITIONS.add(button(71, "checkin:task:create", "CheckinList", "新建打卡任务", 1, "admin", "editor"));
        DEFINITIONS.add(button(72, "checkin:task:delete", "CheckinList", "删除打卡任务", 2, "admin", "editor"));

        // ===== 按钮权限：纪念日 =====
        DEFINITIONS.add(button(73, "memorial:create", "MemorialList", "新建纪念日", 1, "admin", "editor"));
        DEFINITIONS.add(button(74, "memorial:update", "MemorialList", "编辑纪念日", 2, "admin", "editor"));
        DEFINITIONS.add(button(75, "memorial:delete", "MemorialList", "删除纪念日", 3, "admin", "editor"));

        // ===== 按钮权限：记账 =====
        DEFINITIONS.add(button(76, "ledger:entry:create", "LedgerList", "新建流水", 1, "admin", "editor"));
        DEFINITIONS.add(button(77, "ledger:entry:update", "LedgerList", "编辑流水", 2, "admin", "editor"));
        DEFINITIONS.add(button(78, "ledger:entry:delete", "LedgerList", "删除流水", 3, "admin", "editor"));
        DEFINITIONS.add(button(79, "ledger:book:create", "LedgerBooks", "新建账本", 1, "admin", "editor"));

        // ===== 按钮权限：知识库 =====
        DEFINITIONS.add(button(80, "knowledge:base:create", "KnowledgeList", "新建知识库", 1, "admin", "editor"));
        DEFINITIONS.add(button(81, "knowledge:doc:upload", "KnowledgeList", "上传文档", 2, "admin", "editor"));
        DEFINITIONS.add(button(82, "knowledge:rag:ask", "KnowledgeRag", "RAG 问答", 1, "admin"));

        // ===== 按钮权限：AI 配置 =====
        DEFINITIONS.add(button(83, "ai:provider:manage", "AiProviderList", "管理模型供应商", 1, "admin"));

        // ===== 按钮权限：运营 =====
        DEFINITIONS.add(button(84, "recycle:restore", "RecycleBin", "恢复内容", 1, "admin", "editor"));
        DEFINITIONS.add(button(85, "recycle:force-delete", "RecycleBin", "彻底删除内容", 2, "admin", "editor"));
        DEFINITIONS.add(button(86, "tag:create", "TagLibrary", "新建标签", 1, "admin", "editor"));
        DEFINITIONS.add(button(87, "tag:update", "TagLibrary", "编辑标签", 2, "admin", "editor"));
        DEFINITIONS.add(button(88, "tag:delete", "TagLibrary", "删除标签", 3, "admin", "editor"));
        DEFINITIONS.add(button(89, "reminder:settings:save", "ReminderCenter", "保存提醒设置", 1, "admin", "editor"));
        DEFINITIONS.add(button(90, "reminder:trigger", "ReminderCenter", "手动触发提醒", 2, "admin"));
        DEFINITIONS.add(button(91, "notification:read", "ReminderCenter", "标记通知已读", 3, "admin", "editor"));

        // ===== 按钮权限：系统管理 =====
        DEFINITIONS.add(button(92, "system:menu:save", "MenuManage", "保存菜单", 1, "admin"));
        DEFINITIONS.add(button(93, "system:menu:delete", "MenuManage", "删除菜单", 2, "admin"));
        DEFINITIONS.add(button(94, "system:role:save", "RoleManage", "保存角色", 1, "admin"));
        DEFINITIONS.add(button(95, "system:role:delete", "RoleManage", "删除角色", 2, "admin"));
        DEFINITIONS.add(button(96, "system:role:assign", "RoleManage", "分配权限", 3, "admin"));
        DEFINITIONS.add(button(97, "system:user:assign-role", "UserManage", "分配角色", 1, "admin"));
        DEFINITIONS.add(button(98, "system:user:status", "UserManage", "启用/禁用账号", 2, "admin"));
        DEFINITIONS.add(button(99, "system:user:merge", "UserManage", "合并账号", 3, "admin"));
    }
}