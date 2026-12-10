# apps/admin/AGENTS.md — 后台（管理台 + 用户 C 端双形态）

> 通用规则、红线、命令速查在根 [AGENTS.md](../../AGENTS.md)；本文件只放 admin 特有的内容。

## 形态：一个工程，两套排版

- **同一登录入口，按角色渲染两套壳层**（`src/layout/index.vue`）：
  - `admin` / `editor` → `layout/admin/AdminShell.vue`：深墨侧栏 + 表格工作台，页面在 `views/business`、`views/system`。
  - `user` → `layout/user/UserShell.vue`：左侧窄栏 + 右上账号胶囊的 C 端壳层，页面在 `views/user-center`。
- **壳层组件按 `lay-*` 语义分目录**（`layout/components/`，沿用原 vue-pure-admin 命名，两套壳层共用）：
  `lay-navbar`（顶栏 + `LayNavTop` 横向菜单）、`lay-sidebar`（侧栏 + `LayNavItem`）、`lay-tag`（页签）、
  `lay-footer`（页脚）、`lay-search`（菜单搜索）、`lay-setting`（主题抽屉）、`lay-notice`（通知铃铛 + `UserMenu`）、
  `lay-frame`（内嵌 iframe 页）。新增壳层专属组件放对应目录，不要塞进 `components/lr/`。
- 动态菜单的 `meta.layout`（`user` / `admin`）优先；缺省按角色推断。普通用户菜单固定 `/me/*`。
- **免登录入口**：`/explore`（`views/explore`）是默认公开发现页，读取 `/diaries/hall`；登录是 C 端右上角弹窗（`components/lr/LoginDialog.vue`），**不再有独立登录页**，`/login` 重定向到 `/explore?login=1`。
- 登录弹窗支持账号密码、手机号密码与 **GitHub / Google OAuth**。OAuth 跳 `/api/auth/{provider}/authorize?client=ADMIN`，回调页 `views/auth/callback.vue` 解析后端 query（accessToken / roles / permissions / accountId）后落 `defaultEntryPath()`。
- **登录态必须是响应式的**：页面/壳层用 `composables/useLoggedIn.ts`（依赖 `utils/auth.ts` 的 `authRevision`），不要直接拿 `getToken()` 写 computed，否则登录/退出后顶部状态不会刷新。
- **管理员排版切换**：admin 默认管理台；管理台顶栏的切换键可切到 C 端，C 端右上「管理台」可切回。偏好存 `sessionStorage`（`store/modules/shell.ts`），登出重置为管理台；编辑者不提供切换。
- C 端壳层参考 editorial 站点的左侧图标栏：78px 固定窄栏，右侧内容最大 1120px，桌面端右上角悬浮账号/登录胶囊；移动端窄栏变成底部栏。
- 设计系统唯一来源：`src/style/design.scss`。共享品牌色 `#4F46E5`；`.app-admin` 与 `.app-user` 两个作用域分别定义密度与圆角。不要在页面里另写一套主色。
- 共用组件：`components/lr/*`（LrPage / LrTable / LrAccountSelect / LrEmpty / LrIcon / LoginDialog，只放跨壳层通用件）、`components/markdown-editor/*`、`composables/useAdminList.ts`。

## 权限模型（RBAC）

- 路由可见性只认 `sys_role_menu`：后端 `MenuServiceImpl` 按角色关联过滤，`meta.roles` 已不再参与动态路由过滤；前端也不要再按 `meta.roles` 二次过滤动态菜单（静态路由除外）。
- admin 的动态路由会同时包含管理台菜单与 C 端 `/me/*` 菜单（便于切换排版）：管理台侧栏与标签条按 `meta.layout !== 'user'` 过滤，C 端窄栏按 `meta.layout === 'user'` 过滤。
- **按钮权限码 = `menu_type=BUTTON` 的菜单 `name`**（如 `diary:delete`）。登录响应 `permissions` 下发，admin 为 `*:*:*`，前端用 `v-perms` 控制操作按钮。
- 新增页面/按钮必须登记到 `SystemMenuBootstrap`（服务端启动期按 name 幂等补齐，兼容已初始化库，不新增 Flyway V2）。
- **角色分配菜单是拖拽式**：`views/system/role/components/MenuAssignDialog.vue`，左「可分配」拖到右「已分配」；点 `+` / `×` 同样可用。添加子项自动带父级，移除父级会移除子孙。
- 菜单 / 角色的雪花 ID 由后端以字符串下发，前端不要 `Number()` 强转。

## 数据面

- 管理台跨账号查看/维护业务数据走 `/admin/**`（admin/editor 可访问），通过 `LrAccountSelect` 选账号；不要复用 H5 的当前账号接口去“管理别人”。
- `/system/**` 仍仅 admin；`/dashboard/**` 与 `/admin/**` 允许 admin/editor。
- 用户登录后台可使用「账号密码」或「手机号密码」两个页签；不要假设只有管理员能登录。

## 常用约束

- 新增页面模式：`views/<域>/index.vue` + `api/<域>.ts`，请求一律走 `src/utils/http`。
- **列表页表格一律用 `components/lr/LrTable.vue`**：它内置 `loading` 遮罩与空态（`empty-title` / `empty-description`），
  提供 `#toolbar` / `#pagination` 插槽，其余属性透传给 `el-table`（`row-key`、`default-expand-all` 等）。
  不要再手写 `el-table + v-loading + .lr-table-wrap`；工具条被多个表格共用时留在表格外。
- 日记正文是 Markdown 源文：编辑用 `MarkdownEditor`，展示用 `MarkdownPreview`，列表摘要用 `utils/markdown.ts` 的 `markdownExcerpt` 剥语法符号。
- 页面标题下的 `LrPage description` 默认不写——用户明确不要解释性文案，说明放进注释或引导空态。
- 后端分页统一 `current` / `size`（PageQuery），响应 `{ list, total, pageNum, pageSize }`。
- 枚举（可见范围、收/支、状态）按 **int** 下发：1/2/3 或 1/0，不要用字符串比较。
- AI 供应商页字段与 agent `provider_schemas.py` / Java `biz_ai_provider` 对齐；is_default 唯一性在后端保证。
- `views/system/dept` 已删除（后端无部门模块）。
- skip-worktree 文件仍然永不提交。

## 验证

```bash
pnpm typecheck   # vue-tsc
pnpm lint:eslint
pnpm build
pnpm dev         # Vite 8.4.2+；若旧缓存报 init_* 未定义，删 node_modules/.vite 后重启
```

本地 dev（Node ≥22 / pnpm ≥11）；登录账号由 `BOOTSTRAP_ADMIN_USERNAME/PASSWORD` 注入。
