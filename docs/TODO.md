# 待办 TODO — life-upgrade 后台迭代

> 面向新会话/子代理。开工前先读根 `AGENTS.md` + `apps/admin/AGENTS.md`。
> 分支：`feat/life-upgrade`。WS-1 ~ WS-6 已全部落地，逐条见下。
> **未提交的本地改动**：
>
> - `apps/server/src/main/resources/application-dev.yaml`（本地凭据，永不提交）
> - `apps/admin/public/logo.png`（来源不明，永不提交）

## 当前环境状态

| 项                | 状态                                                                |
| ----------------- | ------------------------------------------------------------------- |
| 前端 dev（admin） | `http://localhost:18848` 运行中，Node 24.9.0，pnpm 11.5.3           |
| 后端              | IDEA 调试态跑在 `18080`（`/api` 前缀）；改后端需在 IDE 里重启才生效 |
| 验证工具          | Playwright MCP（浏览器已连 18848）；`ui-verify` skill 可用          |
| 登录              | admin 凭据由 `BOOTSTRAP_ADMIN_USERNAME/PASSWORD` 注入               |

## 并行开发规约

每个 workstream = 一个独立 git worktree + 独立分支：

```bash
git worktree add .claude/worktrees/<branch-name> -b <branch-name> <baseline>
```

- 每个 workstream **只改自己范围内**的文件（下方已标互斥范围）。
- 完成后在 worktree 内 `git commit`（gitmoji + Conventional Commits，结尾加 `Co-Authored-By: Claude <noreply@anthropic.com>`）。
- **不 push**。主工作区按顺序 `git merge --no-ff <branch>` 合入 `feat/life-upgrade`，冲突就地解决。
- 公共验证命令（admin 目录下）：`pnpm typecheck` / `npx eslint <文件>` / `pnpm build`；后端：`./mvnw -q -o compile -DskipTests`。

---

## WS-1 · 通知长连接（SSE 推送）✅ 已完成

**改动**

1. 后端 `NotificationStreamService`：按 accountId 维护 `SseEmitter` 注册表，同账号多标签页各自独立；
   25s 注释帧（`:ping`）保活；完成/超时/异常自动摘除；`push()` 失败只摘那一条连接。
2. `GET /notifications/stream`：返回原始流（不套 `ApiResponse`）。
3. 鉴权：EventSource 不能带请求头，`JwtAuthenticationFilter` **仅对该路径**额外接受 `?token=`。
4. `CachingRequestResponseFilter` 的流式白名单加上该路径，否则事件会被响应缓存吞掉。
5. 前端铃铛：登录建连 → 收到 `ready` 停轮询 → 断开按 3s 起指数退避重连并退回 30s 轮询兜底；访客不建连。
   可选桌面 Notification API（首次点铃铛申请权限，失败静默）。
6. 后台轮询请求传 `silent: true`，服务不可用时不反复弹错误提示。

**验证结果**

- 后端 compile 通过；前端 typecheck / eslint / build 通过。
- 起第二个后端实例（18081）实测：无 token → 401；带 `?token=` → 先收 `event:ready`，
  触发提醒后收到 `event:notification` 且带完整 NotificationVO；32s 后确认真实收到 `:ping` 心跳帧。
- Playwright：旧后端（无该接口）下 SSE 401、指数退避重试，铃铛靠轮询兜底仍能正确显示未读与列表。

**技术债**：`?token=` 会进访问日志；生产建议换成一次性票据或 cookie 方案。

---

## WS-2 · 日记富文本（Markdown）✅ 已完成

**改动**

1. `views/user-center/diary`：写日记抽屉正文换成 `MarkdownEditor`，抽屉 760px、编辑区 300px。
2. 管理台详情抽屉 + C 端详情抽屉改用 `MarkdownPreview` 渲染。
3. 新增 `utils/markdown.ts` 的 `markdownExcerpt(source, max)`：剥掉代码块、图片、链接、标题、列表、
   强调、表格分隔行等语法后截断，列表卡片只显示纯文本。
4. 编辑器外层边框 / 工具栏底色 / 按钮色改走 `--lr-*` token（叶子节点局部覆盖，不动公共组件），深色正常。
5. 后端不变，`biz_diary.content` 继续存 Markdown 源文。

**验证结果**：typecheck / eslint / build 通过；Playwright 实测编辑区可输入并高亮 Markdown；
管理台与 C 端详情抽屉均正确渲染标题/段落/任务列表；列表摘要无语法符号；深色模式正常。

**技术债**：`MarkdownPreview` 打进单独 chunk 约 1.65MB（highlight.js 体积），首屏未加载故可接受，
后续可按需裁剪语言包。

---

## WS-3 · 表格组件统一 + 清说明文案 ✅ 已完成

**改动**

1. 新增 `components/lr/LrTable.vue`：内置 `loading` 遮罩与空态（`empty-title` / `empty-description`，
   默认「暂无数据」），提供 `#toolbar` / `#pagination` 插槽；其余属性（`row-key`、`default-expand-all`、
   `tree-props` 等）经 `$attrs` 透传给内部 `el-table`；列定义仍写在页面里。
2. 11 个表格页面完成替换：打卡、记账、账本、纪念日、回收站、标签、知识库文档、AI 供应商、用户、角色、菜单。
   - 工具条紧邻表格的收进 `#toolbar`；被多个表格共用（打卡 / 标签）或与表格之间夹着汇总块的（记账）保持原位。
3. 删除这些页面 `LrPage` 上的解释性 `description`（含日记管理页、提醒、知识库）。
4. `reminder` / `knowledge` 两页本就没有表格，只删了说明文案。

**验证结果**：typecheck / eslint / build 通过；Playwright 走查账本、记账、打卡（含页签切换）、
用户、角色、菜单（树形）、日记等页面，工具栏/分页/空态/操作列均正常。

**未截图验证**：`回收站`、`标签库` 两个页面当前库里没有对应父菜单（`OpsDir` 缺失），页面上打不开，
仅通过 typecheck / lint / build 保证正确性。

---

## WS-4 · 全局错误提示 ✅ 已完成

`utils/errors.ts` 的 `notifyUserError` + 响应拦截器兜底；同一句文案 1s 内只弹一次。
`PureHttpRequestConfig` 增加 `silent`，后台轮询类请求跳过全局提示。

---

## WS-5 · 注册入口 + 公开日记可见性 ✅ 已完成

`LoginDialog` 增加「注册」页签（手机号 / 密码 / 确认密码 / 昵称），校验对齐后端 `RegisterRequest`，
注册成功自动登录。站点配置种子只登记字段元信息，值留空由管理员在后台填写，前端回落内置默认。

**待用户操作**：库里 `login.hint` 仍是旧文案（bootstrap 只补缺失不覆盖），需在 站点配置 → 登录弹窗 手动改一次。

---

## WS-6 · 组件目录语义化 ✅ 已完成

`layout/components/` 已恢复 `lay-*` 语义目录，两套壳层共用：

| 目录          | 内容                           |
| ------------- | ------------------------------ |
| `lay-navbar`  | 顶栏 + `LayNavTop`（横向菜单） |
| `lay-sidebar` | 侧栏 + `LayNavItem`            |
| `lay-tag`     | 页签条                         |
| `lay-footer`  | 页脚                           |
| `lay-search`  | 菜单搜索浮层                   |
| `lay-setting` | 主题抽屉                       |
| `lay-notice`  | 通知铃铛 + `UserMenu`          |
| `lay-frame`   | 内嵌 iframe 页                 |

`components/lr/` 只留跨壳层通用件（LrPage / LrTable / LrAccountSelect / LrEmpty / LrIcon / LoginDialog）。
`apps/admin/AGENTS.md` 已补目录职责、LrTable 与 Markdown 组件的使用约定。

**验证结果**：typecheck / build 通过；Playwright 实测两套壳层的侧栏、顶栏搜索、主题抽屉、
通知铃铛、页签、页脚均正常；深色模式正常。

---

## 关于「pnpm build 失败」

上一版本 TODO 记录该问题（`ENOENT: scandir dist`）。本次连续多次 `pnpm build` 均成功，
未复现；如再次出现，按原记录排查 `version-rocket` / CDN 回退逻辑在 `closeBundle` 里扫 `dist/` 的时机。

---

## 待办：用户新提出的三项需求 ✅ 已完成（2026-12-10）

1. **分配菜单改成 demo 风格拖拽** ✅ —— 仍是 `vuedraggable`（未新增依赖），改成卡片式双栏：
   拖拽手柄、类型徽标、悬浮操作按钮、拖动时两栏描边、右栏可内部排序、从右栏拖回左栏即取消分配。
2. **日记编写改独立页面** ✅ —— 新增 `views/diary-editor` + `views/diary-detail`，C 端与管理台共用，
   带 `?accountId=` 即跨账号模式；打卡/记账/纪念日同样改成 `views/*-editor`，
   外壳抽成 `components/lr/LrEditorPage.vue`。后端补 `POST/PUT /admin/diaries` 与
   `PUT /admin/checkin/tasks/{id}`、`PUT /checkin/tasks/update/{id}`。
3. **前后台功能对齐** ✅ —— C 端补 AI 对话（SSE 流式）、足迹地图（腾讯地图）、消息中心整页；
   `SystemMenuBootstrap` 补三个 `layout=user` 菜单。

**待用户操作**

- **重启后端**：新的 admin 接口、菜单种子、C 端新页面路由都要后端重启后才生效。
- **腾讯地图 Key**：填 `apps/admin/.env.development` 的 `VITE_TMAP_KEY`；留空时足迹页只显示列表。

**技术债**：编辑页回填靠列表接口按 id 找（后端缺单条查询）；`MarkdownPreview` chunk 约 1.6MB。

## 永不触碰

- 生产库 `123.207.210.150:3306/recordlife` 严禁 DROP
- `.env`、`application-dev.yaml` 本地凭据、skip-worktree 文件（`apps/web/src/views/auth/login/index.vue`）
- 新增 Flyway V2+（V1 是唯一迁移文件，新表走启动期 `CREATE TABLE IF NOT EXISTS` + 幂等补种）
- CI workflow 文件
- **不 push**；所有改动合到 `feat/life-upgrade`，等用户验证后再合 main
