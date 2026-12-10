# 待办 TODO — life-upgrade 后台迭代

> 面向新会话/子代理。开工前先读根 `AGENTS.md` + `apps/admin/AGENTS.md`。
> 分支：`feat/life-upgrade`，基线提交 `9f24089`（彻底移除 i18n + layout 组件语义化）。
> **未提交的本地改动**：
> - `apps/server/src/main/resources/application-dev.yaml`（本地凭据，永不提交）
> - SSE 推送相关（`NotificationStreamService.java` / `NotificationController.java` / `ReminderServiceImpl.java` / `JwtAuthenticationFilter.java` / `CachingRequestResponseFilter.java`）— 用户在另一个会话开发，本次不提交
> - `apps/admin/public/logo.png`（1.3MB 图片，来源不明，永不提交）

## 当前环境状态

| 项                       | 状态                                                                  |
| ------------------------ | --------------------------------------------------------------------- |
| 前端 dev（admin）        | `http://localhost:18848` 运行中，Node 24.9.0，pnpm 11.5.3             |
| 后端                     | `http://localhost:18080`（`/api` 前缀）运行中，已含站点配置与通知 SSE |
| `GET /api/config/public` | 200，配置项由后台填写（代码不预置文案）                               |
| 验证工具                 | Playwright MCP（浏览器已连 18848）；`ui-verify` skill 可用            |
| 登录                     | admin 凭据由 `BOOTSTRAP_ADMIN_USERNAME/PASSWORD` 注入，当前未登录态   |
| **已知问题**             | `pnpm build` 失败：构建后 `vite.config.ts.timestamp-*.mjs` 扫描 `dist/` 报 ENOENT |

## 已知问题：pnpm build 失败

**现象**：构建完成后报 `ENOENT: no such file or directory, scandir 'D:\1\Me\lifeRecord-multi\apps\admin\dist'`。

**分析**：`vite.config.ts` 被编译成 `node_modules/.vite-temp/vite.config.ts.timestamp-*.mjs`，其中有代码在构建后扫描 `dist/` 目录，但该目录此时已被 `rimraf dist` 删除或尚未生成。可能是 `version-rocket` 插件或 CDN 回退逻辑。

**定位**：
- 查 `vite.config.ts` / `build/plugins.ts` 里是否有 `closeBundle` / `writeBundle` 钩子扫 `dist/`
- 或 `version-rocket` 的 `checkVersion` 逻辑

**建议修复**：
- 临时绕过：`mkdir -p dist && pnpm build`（先创建空 dist 目录）
- 根本修复：在扫描 `dist/` 前加 `fs.existsSync` 判断，或改用 `buildEnd` / `closeBundle` 钩子确保目录已生成

## 并行开发规约

每个 workstream = 一个独立 git worktree + 独立分支（从 `9f24089` 切）：

```bash
git worktree add .claude/worktrees/<branch-name> -b <branch-name> 9f24089
```

- 每个 workstream **只改自己范围内**的文件（下方已标互斥范围）。
- 完成后在 worktree 内 `git commit`（gitmoji + Conventional Commits，结尾加 `Co-Authored-By: Claude <noreply@anthropic.com>`）。
- **不 push**。主工作区按顺序 `git merge --no-ff <branch>` 合入 `feat/life-upgrade`，冲突就地解决。
- 全部合完后用户在 `feat/life-upgrade` 验证。
- 公共验证命令（admin 目录下）：`pnpm typecheck` / `npx eslint <文件>` / `pnpm build`；后端：`./mvnw -q -o compile -DskipTests`。

---

## WS-1 · 通知长连接（SSE 推送）⬜ 后端已完成，前端待做

**文件范围（互斥）**：`apps/server/**`（已完成）、`apps/admin/src/api/reminder.ts`、`apps/admin/src/layout/shared/NotificationBell.vue`

### 后端已完成

- `NotificationStreamService.java`：SseEmitter 注册表，心跳 25s，超时/异常自动摘除
- `NotificationController`：`GET /notifications/stream` 接口
- `ReminderServiceImpl`：写通知后调 `push()`
- `JwtAuthenticationFilter`：支持 `?token=` 查询参数鉴权
- 编译通过

### 前端待做

1. `api/reminder.ts` 新增 `openNotificationStream(token: string): EventSource`
2. `NotificationBell.vue` 登录后建 EventSource：
   - 收到消息立即刷新未读数/列表
   - 断线 3s 自动重连，指数退避可选
   - **保留现有轮询作回退**：SSE 不通时退回轮询，通了停轮询
   - 可选桌面 Notification API（首次点铃铛请求权限，失败静默）
3. 访客不建立连接

### 验证

后端已 compile 通过；前端 typecheck/lint/build + Playwright 双标签页实测。

---

## WS-2 · 日记富文本（Markdown）

**文件范围（互斥）**：`apps/admin/src/views/business/diary/**`、`apps/admin/src/views/user-center/diary/**`、`apps/admin/src/utils/`（新摘要工具）

### 现状

日记内容是纯 textarea。仓库已有可复用编辑器：`apps/admin/src/components/markdown-editor/MarkdownEditor.vue` + `MarkdownPreview.vue` + `composables/markdown-editor/*`。

### 需求

1. 新建/编辑日记弹窗「内容」换成 `MarkdownEditor`（**不引入新依赖**）。
2. 详情（管理台抽屉 + C 端弹窗）用 `MarkdownPreview` 渲染。
3. 列表摘要仍纯文本：剥掉 `#` `**` `[]()` ` ``` ` `![]()` 取前 N 字。
4. 编辑器高度 260~320px；弹窗宽度可加到 720~760px；跟随 `--lr-*` token，深色正常。
5. 标题与正文非空校验保持。

### 后端

`biz_diary.content` 是 TEXT，存 Markdown 源文，**后端不改**。

### 验证

typecheck/lint/build + 浏览器实测编辑→保存→详情渲染 Markdown；列表摘要无语法符号。

---

## WS-3 · 表格组件统一 + 清说明文案

**文件范围（互斥）**：`apps/admin/src/components/lr/LrTable.vue`（新）、`apps/admin/src/views/business/{checkin,ledger,ledger/books,memorial,recycle,tags,reminder,knowledge,knowledge/detail,ai-provider}/index.vue`、`apps/admin/src/views/system/{user,role,menu}/index.vue`

> **不要动** `views/business/diary/**` 和 `views/user-center/**`（WS-2 在改）。

### 需求

1. 新建 `LrTable.vue`：封装 el-table 常用能力（`data`/`loading` 内置 v-loading/`empty-text` 默认「暂无数据」/`row-key` 透传/列插槽/工具栏插槽/底部分页插槽）。默认样式统一走 `--lr-*`、圆角、表头底色、深色正常。**API 尽量贴近 el-table，减少页面改动**。
2. 把上述 13 个页面的 el-table 换成 LrTable，列/操作/分页行为完全不变。
3. **删除这些页面 LrPage 上的 `description` 说明文案**（用户明确要求去掉「按账号查看日记内容、可见范围与互动数据，删除会进入该账号的回收站。」这类解释文字）。用户管理页同理。
4. 统一表格区留白/工具栏样式（复用 `.lr-toolbar`）。

### 验证

typecheck/lint/build + 抽查 1~2 页确认分页、操作列、空态还在。

---

## WS-4 · 全局错误提示 ✅ 已完成

**问题**：接口报错（含 SSE 401 等）目前要么静默、要么把后端技术文本弹给用户。

**改动**

1. `apps/admin/src/utils/errors.ts` 新增 `notifyUserError(raw, fallback, show)`：统一失败提示出口，同一句文案 1s 内只弹一次（拦截器和页面 catch 都走它，避免重复弹）。
2. `apps/admin/src/utils/http/index.ts` 响应拦截器：非 401 失败统一走 `notifyUserError(...)` 兜底弹提示（原来完全静默）。401 仍走清 token + 跳发现页，SSE 流接口的 401 由 WS-1 自己处理。

**验证结果**

- 后端返回合法业务提示（如「手机号已被注册」）能正确放行展示。
- typecheck / eslint / build 通过。
- 已知：人为断开后端的端到端弹窗实测未跑（当时后端在线），拦截器逻辑已由注册失败路径间接覆盖。

---

## WS-5 · 注册入口 + 公开日记可见性 ✅ 已完成

**改动**

1. `LoginDialog.vue` 新增「注册」页签：手机号 / 密码 / 确认密码 / 昵称（可选）。前端校验对齐后端 `RegisterRequest`。提交调 `registerAccount`，成功后自动 `loginByPhone` 登录并跳 `defaultEntryPath()`。
2. `login.hint` 种子改为「没有账号？点击上方「注册」即可创建。」（库里旧文案需管理员在站点配置页手动改一次）

**验证结果**（Playwright 实测）

- 3 个页签、4 个注册字段、按钮文案「注册并登录」正确。
- 密码不一致 / 强度不足：前端拦截并给出准确提示。
- 重复手机号：后端返回「手机号已被注册」，正常展示。
- 新号注册 → 自动登录 → 跳 `/me/home`，右上角显示昵称，侧栏切 C 端菜单。
- 未登录访问 `/explore`：公开日记大厅正常渲染，登录按钮显示。

**待用户操作**

- 库里 `login.hint` 仍是旧文案，登录后台手动改一次
- 测试账号「测试用户 13931849504」留在库里，可在后台删除

---

## WS-6 · 组件目录语义化（用户要求，主工作区做）

### 问题（用户原话）

> components下面的lay 应该有地方能复用的吧？比如现在看到的你把layfooter删了，但我系统有这个footer 你起的文件名我又不知道是干什么的，文件夹名称语义化一些。参考之前的啊。

### 现状

原始结构（`git show ab2575a~1:apps/admin/src/layout/components/`）：

```
layout/components/
├── lay-content/   ├── lay-footer/    ├── lay-frame/
├── lay-navbar/    ├── lay-notice/    ├── lay-panel/
├── lay-search/    ├── lay-setting/   ├── lay-sidebar/
└── lay-tag/
```

重构后这些目录被删，替代品散落在两处、命名不统一，用户看不出对应关系：

| 原始          | 现在位置                                             | 说明                                      |
| ------------- | ---------------------------------------------------- | ----------------------------------------- |
| `lay-navbar`  | `layout/admin/AdminTopbar.vue`                       | 命名不一致                                |
| `lay-sidebar` | `layout/admin/AdminSidebar.vue` + `AdminNavItem.vue` |                                           |
| `lay-tag`     | `layout/admin/AdminTags.vue`                         |                                           |
| `lay-footer`  | `layout/shared/AppFooter.vue`                        | 用户特别点名                              |
| `lay-search`  | `components/lr/MenuSearch.vue`                       | 从 layout 目录挪到了 components，语义断了 |
| `lay-setting` | `components/lr/ThemeDrawer.vue`                      | 同上                                      |
| `lay-notice`  | `layout/shared/NotificationBell.vue`                 |                                           |

### 需求

1. 恢复 `layout/components/lay-*/` 目录结构，把替代实现按原语义归位（保留原 `lay-*` 前缀，让用户一眼认出对应关系）：
   - `layout/components/lay-navbar/` ← `AdminTopbar.vue`
   - `layout/components/lay-sidebar/` ← `AdminSidebar.vue` + `AdminNavItem.vue`
   - `layout/components/lay-tag/` ← `AdminTags.vue`
   - `layout/components/lay-footer/` ← `AppFooter.vue`
   - `layout/components/lay-search/` ← `MenuSearch.vue`
   - `layout/components/lay-setting/` ← `ThemeDrawer.vue`
   - `layout/components/lay-notice/` ← `NotificationBell.vue`
2. 同步更新所有 import 路径（`AdminShell.vue`、`UserShell.vue`、`layout/index.vue`、`router/*`）。
3. 更新 `apps/admin/AGENTS.md` 与根 `AGENTS.md` 里的组件路径说明。
4. `components/lr/` 下只保留**跨壳层通用**的业务组件（`LrPage`/`LrEmpty`/`LrIcon`/`LrAccountSelect`/`LoginDialog`），layout 专属的都归位到 `layout/components/`。

### 互斥

需在 WS-1（动 NotificationBell）、WS-3（动 LrTable 相关）合并后执行，或作为最后一个 workstream 合并前做一次全量重命名。**建议最后单独做**，避免和其他 workstream 的 import 冲突。

### 验证

`pnpm typecheck` + `pnpm build` + Playwright 走一遍两套壳层，确认所有 layout 功能（搜索/主题/通知/页签/页脚）仍正常。

---

## 建议执行顺序

1. **WS-4 ✅ + WS-5 ✅** 已提交到 `feat/life-upgrade`（commit `a13898f`）。
2. **WS-1 前端 + WS-2 + WS-3** 三个 worktree 并行（文件范围互斥，无冲突）。WS-1 后端已完成，只剩前端接入。
3. 最后做 **WS-6**（全局重命名），一次性归位目录结构。需在 WS-1/WS-3 合并后执行。
4. 全量回归：`pnpm typecheck` / `eslint` / `build` + Playwright 走两套壳层。
5. 用户在 `feat/life-upgrade` 验证。

## 永不触碰

- 生产库 `123.207.210.150:3306/recordlife` 严禁 DROP
- `.env`、`application-dev.yaml` 本地凭据、skip-worktree 文件（`apps/web/src/views/auth/login/index.vue`）
- 新增 Flyway V2+（V1 是唯一迁移文件）
- CI workflow 文件
- **不 push**；所有改动合到 `feat/life-upgrade`，等用户验证后再合 main
