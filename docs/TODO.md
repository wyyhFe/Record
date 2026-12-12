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

## WS-7 · 彻底移除记账（ledger）功能 ⬜ 待执行

> 目标：把记账功能（账本 + 流水 + 记账标签 + AI 账单分析 + 拍照记账 + 自然语言记账 + 记账提醒 + 仪表盘记账统计）**连表带代码全部删除**。
> 全量触点盘点见 **`docs/specs/ledger-removal-review.md`**（含每处 A/B/C 归类、行号、破坏方式、修复方向）——执行前先读它。
> 每端一个提交，改完跑对应验证命令再换下一端。**菜单清理由用户自己做**（见下方「用户手动操作」）。

### 顺序与验证

| 步骤 | 端 | 验证命令 |
| --- | --- | --- |
| 1 | agent（Python） | `uv run ruff check . && uv run mypy app && uv run pytest` |
| 2 | web（H5） | `npm run type-check` |
| 3 | admin（管理台） | `pnpm typecheck` |
| 4 | server（Java） | `./mvnw verify` |
| 5 | 数据库删表 | 人工 SQL（备份后），见「用户手动操作」 |

### 步骤 1 · agent 域

**整文件删除**

- [ ] `app/ai/ledger_client.py`
- [ ] `app/ai/bill_analysis_router.py` / `bill_analysis_schemas.py` / `bill_analysis_service.py`
- [ ] `app/ai/vision_router.py` / `vision_service.py`（拍照 OCR 记账，纯 bill 专用，无通用视觉能力）
- [ ] `app/ai/prompts/bill-analysis/`（整目录）、`app/ai/prompts/vision-bill/`（整目录）
- [ ] `tests/test_bill_analysis.py`

**局部修改**

- [ ] `app/main.py`：删 import（L18-19,22,30-31）+ lifespan 里 `init_ledger_client`/`init_bill_analysis_service`/`init_vision_service`（L47-49,53-54）+ `include_router` 三条（L91,93）+ FastAPI description 去「账单分析」（L67）
- [ ] `app/ai/graph/tools.py`：删 `query_bill_summary` + `QUERY_BILL_SUMMARY*` 常量与 SPEC + `parse_bill_intent` + `PARSE_BILL_INTENT*` + 相关 helper（`_parse_date`/`_optional_int`/`_resolve_limit`/`_matches_category`/`_matches_keyword`/`_entry_to_dict`/`_build_summary`/`_CN_NUM`/`_INCOME_WORDS`/`_EXPENSE_WORDS`/`_CATEGORY_HINTS`/`_DATE_RE`/`_AMOUNT_RE`/`_CN_AMOUNT_RE`/`_parse_cn_number`/`_detect_amount`/`_detect_direction`/`_detect_category`/`_detect_date_hint`/`ensure_ledger_client`）+ ledger_client import；`_TOOLS` 只留 `DRAFT_DIARY_SPEC`；`PARSE_TOOL_NAMES`/`CARD_KIND_BY_TOOL`/`CARD_REPLY_HINTS` 只留 diary；顶部 docstring 去 ledger 描述。**保留** `draft_diary`/`diary_content_markdown`/`DIRECTION_*`（如仍被引用）。注意：`nodes.py` 靠集合驱动，无需改。
- [ ] `app/ai/service.py`：L111 `card.get("kind") in ("bill","diary")` → 只判 `diary`
- [ ] `app/ai/life_report_schemas.py`：删 `spending_insight`（L42）
- [ ] `app/ai/life_report_service.py`：删 `spending_insight`（L191）；L95 `save_bill_analysis_call_log` **是通用调用日志函数，保留**（可后续改名，勿删）
- [ ] `app/ai/prompts/life-report/system.md`：删 L18 `spendingInsight` JSON 字段说明
- [ ] `tests/test_graph_tools.py`：删 query_bill_summary 相关用例（L40-155 区间聚合/过滤/limit/注册），保留 SSE 帧/ToolResult/draft_diary 用例；`_parse_date` 用例随函数删除一并移除
- [ ] `alembic/versions/`：新增一个迁移 drop `biz_ai_bill_analysis_record`（该表在 agent 域 alembic 建表，见 review §2）

### 步骤 2 · web 端（H5）

**整文件/目录删除**

- [ ] `src/views/ledger/`（整目录：index / books / monthly）
- [ ] `src/views/ai/bill-analysis/`（整目录：index / detail）
- [ ] `src/components/ledger/LedgerEntrySheet.vue`
- [ ] `src/components/ai/AiBillConfirmCard.vue`
- [ ] `src/composables/useLedgerSheet.ts`
- [ ] `src/api/ledger.ts` / `ledger-form.ts` / `books.ts`

**局部修改**

- [ ] `src/router/index.ts`：删 ledger 路由 + `/ai/bill-analysis`（L236）、`/ai/bill-analysis/detail`（L242）
- [ ] `src/components/ui/AppTabbar.vue`：删「记一笔」tab（L46 `__ledger_sheet__`）+ import/`openLedgerSheet`（L5,9,56-58）。⚠️ 主导航变化，重新排布 tab
- [ ] `src/views/home/index.vue`：删 import（L7,11,12）+ `__ledger_sheet__` 快捷入口（L92,107-108）+ 本月收支统计块（L122-123）。⚠️ 首页布局补位
- [ ] `src/App.vue`：删全局记账弹窗挂载（grep 定位）
- [ ] `src/constants/enums.ts`：删 `LedgerType`
- [ ] `src/types/domain.ts`：删 `LedgerBook`(L199)/`LedgerEntry`(L210)/`LedgerEntryPayload`(L223)/`LedgerYearStatistics`(L247)
- [ ] `src/types/api.ts` / `src/types/ai.ts`：删 ledger/bill 类型
- [ ] `src/api/tag.ts`：删 `ledgerType` 参数（保留 tag）
- [ ] `src/api/recycle.ts`：删「记账流水」resourceType 分支（保留回收站）
- [ ] `src/views/profile/recycle/index.vue`：删「记账流水」文案/分支（L77）
- [ ] `src/views/profile/reminder/index.vue`：删每日/月记账提醒两个开关
- [ ] `src/views/profile/tags/index.vue`：删「记账」模块筛选（保留日记标签）
- [ ] `src/utils/format.ts`：删记账格式化（grep 定位）

### 步骤 3 · admin 端

**整文件/目录删除**

- [ ] `src/views/business/ledger/`（整目录：index / books）
- [ ] `src/views/ledger-editor/index.vue`
- [ ] `src/views/user-center/ledger/index.vue`
- [ ] `src/api/ledger.ts`

**局部修改**

- [ ] `src/router/modules/remaining.ts`：删 `MeLedgerEdit /me/ledger/edit`（L132）、`AdminLedgerEdit /ledger/edit`（L138）
- [ ] `src/api/admin.ts`：删「记账」接口段（L170-198）+ import（L10）+ `ledgerType`（L24）
- [ ] `src/api/dashboard.ts`：删 `ledgerCount`（L14,21）、`todayLedgerCount`（L26）
- [ ] `src/views/dashboard/index.vue`：删记账统计卡片（`ledgerCount` L22 / `todayLedgerCount` L27,41 / `ledgerRows` L60 / ledger 项 L70-75）
- [ ] `src/views/user-center/home/index.vue`：删 import（L7）+ `monthEntries`（L30,104,107,120-121）+「记一笔」按钮（L182）+「本月账本/去记账」块（L234-237）
- [ ] `src/views/explore/index.vue`：删「记账」卡片（L115-118）+ 文案（L23）
- [ ] `src/views/business/recycle/index.vue`：删 `ledgerCount`（L33）+「流水」统计（L110）
- [ ] `src/views/business/tags/index.vue`：删 `MODULE_LABELS` 的 2:记账（L33）、`LEDGER_LABELS`（L34）、`ledgerType`（L71-72,80-81,90）。保留日记标签
- [ ] `src/views/business/reminder/index.vue`：删 `ledgerDailyReminderEnabled`/`ledgerMonthlyReminderEnabled`（L35-36,53-59,76-79）
- [ ] `src/utils/format.ts`：删 `2:"记账流水"`（L50）
- [ ] `src/utils/moduleColor.ts`：删 ledger 配色/标签/路由映射（L4,16,30）
- [ ] `src/style/design.scss`：删 `--lr-ledger`（L41，确认无引用后）
- [ ] `src/components/lr/LrEditorPage.vue`：**保留**（通用编写页组件），仅随 ledger 调用方消失

### 步骤 4 · server 域（Java，最重）

**整文件删除**

- [ ] `modules/ledger/`（整目录：BookController / LedgerEntryController / service / 3 个 mapper / entity / dto / vo 全部）
- [ ] `internal/InternalLedgerController.java`
- [ ] `common/enums/LedgerType.java` / `LedgerTagType.java`
- [ ] `common/exception/LedgerException.java`
- [ ] `src/main/resources/prompts/ai/bill-analysis/system.md`

**局部修改（删 ledger 模块后这些会编译失败，必须同步改）**

- [ ] `modules/reminder/service/impl/ReminderServiceImpl.java`：删 import（L6,15-18）+ 字段（L73-74）+ `dispatchDailyLedgerReminders`/`dispatchMonthlyLedgerReminders`（L164+）+ `calculateMonthlyLedgerSummary`（L208）+ record `LedgerMonthlySummary`（L411）+ `.ledgerDailyReminderEnabled`/`.ledgerMonthlyReminderEnabled`（L88-89,106-107）
- [ ] `modules/reminder/model/dto/ReminderSettingRequest.java` + `vo/ReminderSettingVO.java`：删 `ledgerDailyReminderEnabled`/`ledgerMonthlyReminderEnabled`（L18,21 / L19,22）。⚠️ 对外契约变更，前端 reminder 页已同步删
- [ ] `scheduler/ReminderScheduler.java`：删 `dailyLedgerReminder`（L38）、`monthlyLedgerReminder`（L47）两个定时任务
- [ ] `common/enums/ReminderBusinessType.java`：删 `LEDGER_DAILY(2)`（L15）、`LEDGER_MONTHLY(3)`（L17）
- [ ] `modules/dashboard/service/impl/DashboardServiceImpl.java`：删 ledgerByDay 聚合 SQL（L45-46）+ `.ledgerCount`/`.todayLedgerCount`（L57,65,70）
- [ ] `modules/dashboard/model/vo/DashboardStatsVO.java`：删 `ledgerCount`/`todayLedgerCount`
- [ ] `src/test/java/.../dashboard/.../DashboardServiceImplTest.java`：删对应断言
- [ ] `modules/tag/service/impl/TagServiceImpl.java`：删所有 `LedgerTagType`/`ledgerType` 逻辑（import L5、方法参数、`validateLedgerType` L116、各处 `.setLedgerType`/`.eq(UserTag::getLedgerType)`）。**保留 tag 模块与 DIARY**
- [ ] `modules/tag/model/entity/UserTag.java`（L5,44）+ `TagTemplate.java`（L36,39）+ `vo/TagVO.java`：删 `LedgerTagType` import 与 `ledgerType` 字段
- [ ] `common/enums/TagModuleType.java`：删 `LEDGER(2)`，**保留 `DIARY(1)`**
- [ ] `modules/auth/service/impl/AuthServiceImpl.java`：`BUSINESS_WRITE_TABLES` 删 `"biz_ledger_entry"`（L95）
- [ ] `modules/system/bootstrap/SystemMenuBootstrap.java`：删 `MeLedger` 菜单（L252-253）+ 所有 `ledger:*` 按钮权限（L304-308+）+ `startsWith("Ledger")` 判断（L192）。⚠️ 存量 `sys_menu` 行不会自动消失 → 用户手动清理（见下）
- [ ] `src/main/resources/prompts/ai/agent/life-record.md`：去「记账」字样（L1）
- [ ] `src/main/resources/application.yaml`：删 `- ledger/`（L124，先确认用途）
- [ ] `common/exception/ErrorCode.java`：删 `LEDGER_ERROR(44010)`（L34，确认无引用后）
- [ ] `db/migration/V1__baseline.sql`：**不改历史迁移**（红线）。表结构见「用户手动操作」

### 用户手动操作（不由 AI 执行）

- [ ] **清理存量菜单**：`sys_menu` 删 `MeLedger` 及 `ledger:*` 按钮权限行，`sys_role_menu` 删对应关联（`SystemMenuBootstrap` 已插入生产库，代码删除不会自动清除，否则菜单残留点进去 404）
- [ ] **删表**（备份后人工 SQL，勿动 Flyway 历史）：`biz_ledger_book` / `biz_ledger_entry` / `biz_ledger_entry_tag_rel` / `biz_ai_bill_analysis_record`
- [ ] **重启后端**：菜单种子、reminder 契约、dashboard 统计变更需重启生效

### 文档同步

- [ ] `AGENTS.md`（L8 产品定位去「记账」）、`apps/server/AGENTS.md`、`apps/agent/AGENTS.md`
- [ ] `apps/web/README.md`（L3,23,26,28,37,38）、`apps/server/README.md`（L25,40）、`apps/agent/README.md`（L3,32）
- [ ] `apps/web/docs/功能闭环清单.md`、`功能汇总清单.md`（删记账条目）
- [ ] `docs/specs/agent-integration-plan.md`：`query_bill_summary`/`parse_bill_intent` 契约（L243-254）标「已下线」
- [ ] `docs/specs/admin-redesign.md`（L11,27,53,87,121）、`apps/agent/VERIFY.md`（L16,50-52 删账单分析验证节）
- [ ] `CHANGELOG.md` / `docs/TODO.md` 历史记录：**保留原文不改**

### 回归影响面

- 后端编译/单测：dashboard、reminder、tag、auth 四模块；`./mvnw verify`
- agent：AI 聊天（不再暴露查账工具）、life-report 生成（无 spendingInsight 且不报错）
- web：`npm run type-check` + 首页布局、底部 tabbar、AI 助手页、reminder/tags/recycle 页
- admin：`pnpm typecheck` + 仪表盘、用户中心首页、explore、业务侧栏（记账菜单消失）、tags/reminder/recycle
- 跨端：登录/幽灵账号收养（auth 表清单改动）、菜单加载（清理后无 404）

### 技术债 / 风险

- **存量菜单残留**是最大隐患，漏清理会出现「菜单还在但 404」
- **tag 模块误伤**：tags 是日记/记账共用系统，删过头连累日记标签
- `call_log.save_bill_analysis_call_log` 是通用调用日志函数，life-report 仍用，**勿删**
- **Flyway V1 不可改**（红线），删表只能人工 SQL
- vision 是纯记账专用（非通用能力），可整删，交付时点明「无通用视觉能力被牺牲」

---

## 永不触碰

- 生产库 `123.207.210.150:3306/recordlife` 严禁 DROP
- `.env`、`application-dev.yaml` 本地凭据、skip-worktree 文件（`apps/web/src/views/auth/login/index.vue`）
- 新增 Flyway V2+（V1 是唯一迁移文件，新表走启动期 `CREATE TABLE IF NOT EXISTS` + 幂等补种）
- CI workflow 文件
- **不 push**；所有改动合到 `feat/life-upgrade`，等用户验证后再合 main
