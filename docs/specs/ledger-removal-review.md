# 删除「记账(ledger)」功能 — 审查文档

> 目的：把系统里的记账功能（账本 + 流水 + 记账标签 + AI 账单分析 + 记账提醒 + 仪表盘记账统计）整体下线并清理代码。
> 状态：**仅审查，未动代码**。本文档是删除前的全量触点盘点与风险清单，供你拍板删除范围与顺序。
> 勘察基线：commit `2f8e230`，分支 `feat/life-upgrade`，日期 2026-12-12。

---

## 0. 一句话结论

记账**不是孤立模块**，它被五条链路横向依赖：**仪表盘统计、定时提醒、标签系统、AI 账单分析/拍照记账、菜单初始化**。直接删 `modules/ledger` 目录会让后端**编译不过**（reminder、tag、dashboard、auth 都 import 了 ledger 的类）。这是一次"拆纠缠"为主的删除，纯删文件只占一半工作量。

---

## 1. 记账功能的真实边界（先定删除范围）

记账在产品上由这些能力组成，删除意味着全部下线：

| 能力 | 说明 | 数据表 |
|---|---|---|
| 账本 | 多账本管理 | `biz_ledger_book` |
| 收支流水 | 记一笔、月度/年度流水、分类统计 | `biz_ledger_entry` |
| 流水标签 | 流水打标签（支出/收入 × 标签） | `biz_ledger_entry_tag_rel` + 复用 `biz_user_tag` |
| 记账提醒 | 每日记账提醒、月记账报告（定时任务） | `biz_reminder_plan`（`business_type`=2/3） |
| AI 账单分析 | 选月份出收支分类占比 + AI 总结 | `biz_ai_bill_analysis_record` |
| 拍照 OCR 记账 | 图片→结构化账单意图 | 无独立表（走 AI 调用日志） |
| 自然语言记账 | "午饭花了32"→建流水（AI 工具） | 无独立表 |
| 仪表盘记账统计 | 首页/管理台展示记账数量 | 无独立表（聚合查询） |

---

## 2. 数据库表（删数据 vs 删表，需你决策）

记账相关表共 4 张，全部在 server 域 `V1__baseline.sql`（Flyway）：

| 表 | 归属写入方 | 删除方式 |
|---|---|---|
| `biz_ledger_book` | server（业务） | 可 DROP |
| `biz_ledger_entry` | server（业务） | 可 DROP，但见下方 ⚠️ |
| `biz_ledger_entry_tag_rel` | server（业务） | 可 DROP（`entry_id`/`tag_id` 无外键约束，仅唯一索引 `uk_ledger_entry_tag_rel`） |
| `biz_ai_bill_analysis_record` | **agent 域**（Python alembic 建表+写入） | 归 agent，见下方 ⚠️ |

⚠️ **红线冲突，必须你拍板**（`AGENTS.md` 红线 1：生产库严禁 DROP，`123.207.210.150:3306/recordlife`）：

1. **代码删除 ≠ 删表**。建议做法：代码全部下线，**表保留但停止读写**（数据留存可回溯）；如果确实要清数据，单独走一次人工 SQL（备份后 DROP/TRUNCATE），不塞进这次代码改动。
2. `biz_ledger_entry` 出现在 `AuthServiceImpl.BUSINESS_WRITE_TABLES`（幽灵账号收养时统计"该账号是否写过业务数据"）。删表会让这段列表引用悬空 → 见 §3.3。
3. `biz_ai_bill_analysis_record` 在 `V1__baseline.sql`（server Flyway）和 agent alembic `0001_agent_ai_tables.py` **都建了同名表**。它是 agent 域的账单分析记录表。删除时两处建表语句都应移除；但因 Flyway `V1` 已在生产跑过、**不能改历史迁移**，代码里删即可，表本身按红线保留。

---

## 3. 跨模块纠缠（删除的真正难点）

下面每一处，删掉 ledger 模块后都会**编译失败**或**运行时异常**，必须同步改。

### 3.1 reminder 模块 — 耦合最深 ⚠️

`modules/reminder/service/impl/ReminderServiceImpl.java` 直接 import 并注入 ledger 的 mapper 和 entity：

- import：`LedgerType`、`LedgerBookMapper`、`LedgerEntryMapper`、`LedgerBook`、`LedgerEntry`
- 字段：`ledgerEntryMapper`、`ledgerBookMapper`
- 方法：`dispatchDailyLedgerReminders()`、`dispatchMonthlyLedgerReminders()`、`calculateMonthlyLedgerSummary()`、内部 record `LedgerMonthlySummary`
- DTO/VO 字段：`ReminderSettingRequest.ledgerDailyReminderEnabled` / `ledgerMonthlyReminderEnabled`、`ReminderSettingVO` 同名字段
- 调度：`scheduler/ReminderScheduler.java` 的 `dailyLedgerReminder()`、`monthlyLedgerReminder()` 两个 `@Scheduled`
- 枚举：`common/enums/ReminderBusinessType.java` 的 `LEDGER_DAILY(2)`、`LEDGER_MONTHLY(3)`

**破坏方式**：删 ledger 模块 → reminder 编译不过（找不到 `LedgerEntryMapper`/`LedgerEntry`）。
**修复方向**：
- 删掉两个 dispatch 方法 + 两个 Scheduler 定时任务 + `calculateMonthlyLedgerSummary` + `LedgerMonthlySummary`
- 删掉 `ReminderBusinessType.LEDGER_DAILY` / `LEDGER_MONTHLY` 两个枚举值
- 删掉 request/VO 里的 `ledgerDailyReminderEnabled` / `ledgerMonthlyReminderEnabled` 字段
- ⚠️ **接口契约变更**：`ReminderSettingVO` 是给前端的返回结构，删字段 = 前端 reminder 页（`apps/web/src/views/profile/reminder`、`apps/admin/src/views/business/reminder`）同步改。这属于**对外契约破坏**，需你确认可破坏性变更。

### 3.2 dashboard 模块

`modules/dashboard/service/impl/DashboardServiceImpl.java`：

- 聚合 SQL 直接查 `biz_ledger_entry`：`SELECT entry_date, COUNT(*) FROM biz_ledger_entry`、`SELECT COUNT(*) FROM biz_ledger_entry WHERE deleted_at IS NULL`
- VO 字段：`DashboardStatsVO.ledgerCount`、`todayLedgerCount`（builder `.ledgerCount(...)` / `.todayLedgerCount(...)`）
- 测试：`src/test/java/.../dashboard/service/impl/DashboardServiceImplTest.java`

**破坏方式**：删表/删模块后 SQL 报错、VO 字段悬空、单测失败。
**修复方向**：删掉 ledgerByDay 聚合、VO 两个 ledger 字段、单测里对应断言。仪表盘从"N 个统计项"变"N-1 个"，前端 `apps/admin/src/views/dashboard/index.vue` 的 `ledgerRows`/`ledgerCount`/`todayLedgerCount` 同步删。

### 3.3 auth 模块 — 幽灵账号收养

`modules/auth/service/impl/AuthServiceImpl.java:95`，`BUSINESS_WRITE_TABLES` 列表包含 `"biz_ledger_entry"`（用于判断被收养的幽灵账号在新库是否已有业务写入）。

**破坏方式**：删表后这是悬空字符串（不会编译失败，因为只是字符串字面量），但语义上指向不存在的表。
**修复方向**：从列表移除 `"biz_ledger_entry"`。**改动极小、低风险**，但属于 auth 登录/收养链路，回归时需覆盖"幽灵账号收养"场景。

### 3.4 tag 模块 — 共用系统，只能局部拆 ⚠️

**关键认知：tags 是跨模块共用系统，DIARY 和 LEDGER 是它的两个 module，删记账不能删整个 tag 模块。**

- 枚举：`common/enums/TagModuleType.java` 有 `DIARY(1)`、`LEDGER(2)`；`common/enums/LedgerTagType.java` 有 `EXPENSE(1)`、`INCOME(2)`（**ledger 专用**）
- entity：`UserTag`、`TagTemplate` 都有 `moduleType`（DIARY/LEDGER）和 `ledgerType` 字段
- service：`TagServiceImpl` 大量 `ledgerType` 逻辑——`listTemplates(moduleType, ledgerType)`、`listUserTags(...)`、`validateLedgerType(...)`、`ensureUniqueName(..., ledgerType, ...)`，以及所有 `.setLedgerType` / `.eq(UserTag::getLedgerType, ...)`
- 表：`biz_tag_template`、`biz_user_tag` 都有 `module_type`（注释 `1=DIARY 2=LEDGER`）和 `ledger_type` 列，且 `biz_user_tag` 的唯一键 `uk_user_tag_account_module_ledger_name` 含 `ledger_type`
- DIARY 模块的日记标签完全复用这套，必须保留

**破坏方式**：删整个 tag 模块 → 日记标签功能一起没了（**误伤**）。直接删 `LedgerTagType` → tag 模块编译不过。
**修复方向**：
- 删 `LedgerTagType.java`（ledger 专用枚举，可整删）
- `TagModuleType` 删掉 `LEDGER(2)` 值，**保留 `DIARY(1)`**
- `TagServiceImpl` 移除所有 `ledgerType` 相关参数、校验（`validateLedgerType`）、查询条件；`UserTag`/`TagTemplate` 的 `ledgerType` 字段与 `TagVO.ledgerType` 删掉
- ⚠️ `biz_user_tag` / `biz_tag_template` 的 `module_type`/`ledger_type` **列建议保留**（DIARY 还在用 `module_type`；`ledger_type` 列闲置无害，避免动表结构）。唯一键含 `ledger_type` 也保留即可。
- 前端标签页（`apps/web/src/views/profile/tags`、`apps/admin/src/views/business/tags`）的"模块筛选：日记/记账"和"支出/收入"筛选同步删。

### 3.5 internal 接口 — AI 域跨端读取

- `internal/InternalLedgerController.java`：`GET /internal/ledger/range-entries`、`GET /internal/ledger/book`，专供 agent 的 `ledger_client` 调用。**可整文件删**（ledger 专用）。
- `internal/InternalReportController.java`：只暴露 `diaries`/`checkins`/`memorials` 三类，**不含账单**，与 ledger 无关，**保留**。

**破坏方式**：删 ledger 模块 → `InternalLedgerController` 编译不过（引用 `LedgerEntryVO`/`LedgerBookVO`）。
**修复方向**：整删 `InternalLedgerController.java`；agent 侧 `ledger_client.py` 同步删（见 §4）。

### 3.6 菜单初始化 — SystemMenuBootstrap

`modules/system/bootstrap/SystemMenuBootstrap.java`：

- L192：菜单名以 `Ledger` 开头的判断（`menuName.startsWith("Ledger")`）
- L252-253：`page(102, "MeLedger", ... "/me/ledger", "user-center/ledger/index", "记账", "ep:wallet", ...)` — C 端用户菜单项
- L304-308+：按钮权限 `ledger:entry:create`/`update`/`delete`、`ledger:book:create` 等

**破坏方式**：删 `user-center/ledger/index.vue` → 菜单指向不存在的组件 → **运行时菜单 404**（菜单是后端下发，存量数据库里已插入这些菜单行）。
**修复方向**：
- 删掉 `MeLedger` 菜单定义、所有 `ledger:*` 按钮权限定义、L192 的 `startsWith("Ledger")` 判断
- ⚠️ **存量数据库问题**：`SystemMenuBootstrap` 是启动时往 `sys_menu` 插菜单。已经插入生产库的 ledger 菜单行**不会因为代码删除而自动消失**。需要一个清理动作（启动清理逻辑 / 人工 SQL 删 `sys_menu` 里 ledger 相关行 + `sys_role_menu` 关联），否则管理台侧栏和 C 端菜单仍显示"记账"但点进去 404。这是**最容易漏掉的一处**。

### 3.7 AI 提示词（server 侧）

`src/main/resources/prompts/ai/agent/life-record.md`：开头 `你是生活记录场景专家，熟悉日记、记账、提醒、回忆等能力。` — 提到记账但只是场景描述。
**修复方向**：删掉"记账"字样即可，无逻辑影响。同目录的 `prompts/ai/bill-analysis/system.md` 是 AI 账单分析提示词，**整删**。

### 3.8 配置

`src/main/resources/application.yaml:124`：`- ledger/` （某路径白名单/扫描项，需确认是 Flyway location 还是别的）。
**修复方向**：确认该项用途后移除；低风险。

---

## 4. Python agent 域（AI 账单分析 + 拍照记账）

### 4.1 纯 ledger/账单专用，可整文件删（A 类）

| 文件 | 说明 |
|---|---|
| `app/ai/ledger_client.py` | 调 Java `/internal/ledger/*` 的客户端（含 `init_ledger_client`） |
| `app/ai/bill_analysis_router.py` | 路由 `/ai/bill-analysis`、`/ai/bill-analysis/history` |
| `app/ai/bill_analysis_schemas.py` | `BillAnalysisRequest` 等 |
| `app/ai/bill_analysis_service.py` | 账单分析 service（含 `init_bill_analysis_service`） |
| `app/ai/vision_router.py` | 路由 `/ai/vision/parse-bill`（拍照记账） |
| `app/ai/vision_service.py` | `VisionService.parse_bill`，拍照 OCR 记账 |
| `app/ai/prompts/bill-analysis/system.md` | 账单分析提示词 |
| `app/ai/prompts/vision-bill/system.md` | 拍照记账提示词 |
| `tests/test_bill_analysis.py` | 账单分析测试 |
| `alembic/versions/`（新增一个迁移） | 删/弃用 `biz_ai_bill_analysis_record`（见 §2 ⚠️） |

### 4.2 LangGraph 工具 — 需局部拆（B 类）

`app/ai/graph/tools.py`：

- `query_bill_summary(user_id, args)`（L121）+ 常量 `QUERY_BILL_SUMMARY_*` — 查账工具，调 `get_ledger_client()`
- `parse_bill_intent` — 自然语言记账解析工具
- import：`from app.ai.ledger_client import LedgerClient, LedgerEntry, get_ledger_client`（L30）
- `CARD_KIND_BY_TOOL`（L87 附近）里 `bill` 分支 — 前端确认卡 `{kind: "bill"|"diary", payload}`，**diary 分支保留**

**破坏方式**：删 `ledger_client.py` → `tools.py` import 失败 → agent 起不来。
**修复方向**：删 `query_bill_summary`/`parse_bill_intent` 两个工具 + 常量 + ledger_client import；graph builder 里对应的工具注册节点同步移除。**保留** `draft_diary` 和 `diary` 确认卡分支（日记功能不动）。
**同步**：`app/ai/service.py:111` 的 `card.get("kind") in ("bill", "diary")` 改为只判断 `diary`。工具契约文档 `docs/specs/agent-integration-plan.md` 的 `query_bill_summary`/`parse_bill_intent` 行标记废弃。

### 4.3 拍照记账 vs 通用视觉能力 — 边界澄清

`vision_service.py` 的 `VisionService` **只有 `parse_bill` 一个方法**，是纯拍照记账专用，**不是通用视觉能力**。删记账 = 整删 `vision_service.py` + `vision_router.py` + `prompts/vision-bill/`，无通用能力损失。`main.py` 的 `init_vision_service(...)` 调用一并删。

### 4.4 life-report（AI 人生报告）— 只需微调 ⚠️

`life_report_service.py` / `life_report_schemas.py` / `report_client.py` 依赖 Java `/internal/report/{diaries,checkins,memorials}`，**不依赖 ledger**，报告功能本身**保留**。只有两处记账痕迹：

- `life_report_schemas.py:42` + `life_report_service.py:191`：`spending_insight`（`spendingInsight`，"消费/记账观察"字段）
- `life_report_service.py:95`：复用 `call_log.save_bill_analysis_call_log(...)` 记调用日志（scene 复用账单分析的口径）
- `prompts/life-report/system.md:18`：`"spendingInsight": "消费/记账观察…"` JSON schema 说明

**修复方向**：
- 删 `spending_insight` 字段（schemas + service + prompt JSON 说明）。⚠️ 这是**报告出参契约变更**，前端 life-report 页若展示该字段需同步删（当前 `apps/web/src/views/ai/life-report/` grep 未见展示，低风险，但要回归确认）。
- `save_bill_analysis_call_log` 是**通用调用日志函数**（`call_log.py`，scene 区分场景），删账单分析后 life-report 仍在用它 → **保留该函数**，或改名为通用名。不要因删账单而误删它。

---

## 5. Web H5 端（`apps/web`）

### 5.1 纯 ledger 专用，可整文件/目录删（A 类）

| 路径 | 说明 |
|---|---|
| `src/views/ledger/`（整目录） | `index.vue`、`books/index.vue`、`monthly/index.vue` |
| `src/components/ledger/LedgerEntrySheet.vue` | 全局记账弹窗 |
| `src/composables/useLedgerSheet.ts` | 记账弹窗 composable |
| `src/api/ledger.ts` | `/ledger/statistics/*`、`/ledger/entries/*` |
| `src/api/ledger-form.ts` | 记账表单 |
| `src/api/books.ts` | `/books/*` 账本接口 |
| `src/views/ai/bill-analysis/`（整目录） | `index.vue`、`detail.vue` AI 账单分析 |
| `src/components/ai/AiBillConfirmCard.vue` | AI 记账确认卡 |

### 5.2 共用文件里嵌了 ledger，需局部删（B 类）⚠️

| 文件 | ledger 内容 | 处理 |
|---|---|---|
| `src/router/index.ts` | ledger 路由 + `/ai/bill-analysis`(L236)、`/ai/bill-analysis/detail`(L242) | 删这些路由项 |
| `src/components/ui/AppTabbar.vue` | **"记一笔"是底部 tabbar 一项**（L46 `__ledger_sheet__`）、import + `openLedgerSheet`(L5,9,56-58) | 删 tab 项 + 弹窗逻辑。⚠️ **改变主导航** |
| `src/views/home/index.vue` | 首页 import `fetchPeriodStatistics`/`useLedgerSheet`/`LedgerType`(L7,11,12)、`__ledger_sheet__` 快捷入口(L92,107-108)、本月收支统计(L122-123) | 删记账快捷入口 + 收支统计块。**首页布局变更** |
| `src/App.vue` | ledger 相关（grep 命中） | 定位后删（疑为全局弹窗挂载） |
| `src/constants/enums.ts` | `LedgerType`(INCOME/EXPENSE) | 删 |
| `src/types/domain.ts` | `LedgerBook`(L199)、`LedgerEntry`(L210)、`LedgerEntryPayload`(L223)、`LedgerYearStatistics`(L247)、标签注释(L254) | 删这些 interface |
| `src/types/api.ts`、`src/types/ai.ts` | ledger/bill 类型 | 定位后删 |
| `src/api/tag.ts` | 标签接口含 ledgerType 参数 | 保留 tag，删 ledgerType 参数 |
| `src/api/recycle.ts` | 注释 `resourceType 2=记账流水` | 保留回收站，处理"流水"类型分支 |
| `src/views/profile/recycle/index.vue` | 文案"日记和记账流水…"(L77) | 删"记账流水"分支/文案 |
| `src/views/profile/reminder/index.vue` | 每日/月记账提醒开关 | 删两个开关 |
| `src/views/profile/tags/index.vue` | 模块筛选含"记账" | 删记账模块筛选 |
| `src/utils/format.ts` | 可能含记账格式化 | 定位后删 |

### 5.3 看着相关其实无关，别动（C 类）

`src/views/ai/index.vue`（AI 助手主体，仅可能提到账单分析入口，删入口即可）、`src/views/ai/model-settings/index.vue`、`src/views/notifications/index.vue`（通知中心，可能有记账提醒通知类型需核对）、`src/components/ui/LineIcon.vue`/`SkeletonList.vue`/`AppPageHeader.vue`/`src/styles/app.css`（共用 UI，grep 命中多为注释或无关）、`vite.config.ts`（命中疑为 proxy 注释）。

### 5.4 产品影响 ⚠️

删记账后：
- **底部 tabbar 少一个主入口**（"记一笔"），主导航变化，需重新调 tab 排布。
- **首页少一块收支概览**，布局需补位或留白。
- AI 助手里的"查账""自然语言记账""拍照记账"技能全部失效（prompt/工具已删，需确认 AI 助手不会推荐已下线功能）。

---

## 6. Admin 管理台（`apps/admin`）

### 6.1 纯 ledger 专用，可整文件/目录删（A 类）

| 路径 | 说明 |
|---|---|
| `src/views/business/ledger/`（整目录） | `index.vue`、`books/index.vue` |
| `src/views/ledger-editor/index.vue` | 记账编写页（C端/管理台共用） |
| `src/views/user-center/ledger/index.vue` | C 端"我的记账"页（菜单 102 指向它） |
| `src/api/ledger.ts` | ledger 类型 + `/books/*`、`/ledger/*` 接口 |

### 6.2 共用文件里嵌了 ledger，需局部删（B 类）⚠️

| 文件 | ledger 内容 | 处理 |
|---|---|---|
| `src/router/modules/remaining.ts` | L110 注释、L132 `MeLedgerEdit /me/ledger/edit`、L138 `AdminLedgerEdit /ledger/edit` | 删两条路由 |
| `src/api/admin.ts` | L10 import ledger 类型、L24 `ledgerType`、L29 注释、L170-198 整段"记账"接口（`getAdminLedgerBooks`/`createAdminLedgerBook`/`getAdminLedgerEntries`） | 删记账接口段；L24 `ledgerType` 字段属标签相关需一并处理 |
| `src/api/dashboard.ts` | `ledgerCount`(L14,21)、`todayLedgerCount`(L26) | 删字段 |
| `src/views/dashboard/index.vue` | `ledgerCount`(L22)、`todayLedgerCount`(L27,41)、`ledgerRows`(L60)、`ledger` 统计项(L70-75) | 删记账统计卡片 |
| `src/views/user-center/home/index.vue` | import ledger(L7)、`monthEntries`(L30)、`getLedgerEntryList`(L104,107)、L182"记一笔"按钮、L234-237"本月账本/去记账"块 | 删本月账本块 + 记一笔按钮 |
| `src/views/explore/index.vue` | L23 文案、L115-118"记账"卡片 | 删记账卡片 + 文案改写 |
| `src/views/business/recycle/index.vue` | `ledgerCount`(L33)、L110"流水 {{ledgerCount}}" | 删流水统计 |
| `src/views/business/tags/index.vue` | `MODULE_LABELS`(L33 含"2:记账")、`LEDGER_LABELS`(L34)、`moduleFilter`、`ledgerType`(L71-72,80-81,90) | 删记账模块/收支筛选，**保留日记标签** |
| `src/views/business/reminder/index.vue` | `ledgerDailyReminderEnabled`(L35,53,76)、`ledgerMonthlyReminderEnabled`(L36,58,77) | 删两个记账提醒开关 |
| `src/components/lr/LrEditorPage.vue` | L5 注释提到四个编写页共用（日记/打卡/记账/纪念日） | **保留组件**，删 ledger 调用方即可（组件本身通用） |
| `src/utils/format.ts` | L50 `2: "记账流水"` | 删该映射 |
| `src/utils/moduleColor.ts` | `ledger:"#10b981"`(L4)、`ledger:"记账"`(L16)、`path.startsWith("/ledger")`(L30) | 删 ledger 配色与路由映射 |
| `src/style/design.scss` | `--lr-ledger:#10b981`(L41) | 删该 CSS 变量（确认无他处引用后） |

---

## 7. 文档与元数据清理

| 文件 | ledger 内容 | 处理 |
|---|---|---|
| `AGENTS.md` | L8 "（记账、日历…）"、模块/链路描述 | 改产品定位描述 |
| `apps/server/AGENTS.md`、`apps/agent/AGENTS.md` | 各 2 处 ledger 提及 | 同步 |
| `apps/web/README.md` | L3、L23、L26、L28、L37、L38 目录/功能描述 | 改目录树与功能列表 |
| `apps/server/README.md` | L25 ledger 模块、L40 internal 描述 | 改 |
| `apps/agent/README.md` | L3 "账单分析"、L32 `ledger_client.py` | 改 |
| `apps/web/docs/功能闭环清单.md`、`功能汇总清单.md` | 10 / 26 处记账条目 | 删记账条目 |
| `docs/specs/agent-integration-plan.md` | `query_bill_summary`/`parse_bill_intent` 工具契约(L243-254)、B2/B3 批次(L147-174)、L270 前端确认卡 | 标记废弃或删（历史契约文档，建议加"已下线"标注而非删除历史） |
| `docs/specs/admin-redesign.md` | L11、L27、L53 ledger 配色、L87/L121 记账管理页 | 改 |
| `docs/TODO.md` | L84、L85、L89、L148 记账相关历史记录 | 历史记录，建议保留但标注 |
| `CHANGELOG.md` | 3 处 | 历史发版记录，**保留不改** |
| `apps/agent/VERIFY.md` | L16、L50-52 账单分析验证步骤 | 删该验证节 |

---

## 8. 建议的删除顺序（低风险 → 核心）

> 每步一个提交，push 分支后你在服务器验证再合 main（`AGENTS.md` 红线 2）。**表数据按红线保留，本次只删代码。**

1. **agent 域**：删 bill/vision/ledger_client 文件 + tools.py 两个工具 + main.py 挂载 + life-report 的 spending_insight。验证 `uv run ruff check . && uv run mypy app && uv run pytest`。
2. **web 端**：删 ledger 页面/组件/api/路由 + tabbar"记一笔" + 首页收支块 + reminder/tags/recycle 的记账分支。验证 `npm run type-check`。
3. **admin 端**：删 ledger 页面/路由/api/dashboard 卡片/home 块/tags·reminder·recycle 记账分支 + moduleColor/design.scss。验证 `pnpm typecheck`。
4. **server 域（最后，最重）**：删 `modules/ledger` + `InternalLedgerController` + reminder 的 ledger dispatch/枚举/字段 + dashboard ledger 统计 + tag 的 ledgerType 拆解 + `LedgerType`/`LedgerTagType`/`LedgerException` 枚举 + `SystemMenuBootstrap` 菜单/权限 + auth 表清单移除 + prompts 清理 + application.yaml。验证 `./mvnw compile`（全量 `./mvnw verify`）。
5. **菜单存量清理**：`sys_menu`/`sys_role_menu` 里 ledger 菜单与权限行的清理（人工 SQL 或启动清理逻辑），**单独一次操作**。
6. **（可选，需单独授权）数据清理**：备份后清理 `biz_ledger_*` 数据，不在本次代码改动范围。

---

## 9. 待你决策项（拍板后我再动手）

1. **表数据要不要删？** 建议：代码全下线，表保留停读写（可回溯）。要清数据则单独走人工 SQL。→ 见 §2 红线。
2. **对外契约破坏是否可接受？** `ReminderSettingVO` 删字段、life-report 出参删 `spendingInsight`、H5 tabbar/首页布局变化 — 都是**前端可感知的破坏性变更**。确认可一次性破坏，还是要留兼容字段（返回 null/停用开关）过渡。
3. **存量菜单怎么清？** `SystemMenuBootstrap` 已插入生产库的 ledger 菜单/权限行，代码删除不会自动消失。倾向：给一次人工 SQL 清理（附在交付里），还是写启动清理逻辑。
4. **本次删代码 + 删表，还是只删代码？** 若只删代码，`biz_ledger_entry` 等表保留，`AuthServiceImpl`/`SystemMenuBootstrap` 按上文章节微调即可。

---

## 10. 回归影响面（删完必测）

- **后端编译/单测**：`./mvnw verify`（重点 dashboard、reminder、tag、auth 四个模块）
- **agent**：`uv run ruff check . && uv run mypy app && uv run pytest`；AI 助手聊天（确认不再暴露查账工具）、life-report 生成（确认无 spendingInsight 且不报错）
- **web**：`npm run type-check`；首页布局、底部 tabbar、AI 助手页、reminder 设置页、tags 页、recycle 页
- **admin**：`pnpm typecheck`；仪表盘、用户中心首页、explore、业务侧栏（记账菜单应消失）、tags、reminder、recycle
- **跨端**：登录/幽灵账号收养（auth 表清单改动）、菜单加载（存量菜单清理后无 404）

---

## 11. 风险与技术债

- **存量菜单残留**（§3.6）是最大隐患，漏掉会出现"菜单还在但 404"。
- **tag 模块误伤**：tags 是共用系统，删过头会连累日记标签。
- **call_log.save_bill_analysis_call_log** 是通用调用日志函数，life-report 仍用，别误删。
- **Flyway 历史迁移不可改**（红线），表删除只能走人工 SQL。
- **vision 是纯记账专用**（非通用能力），可整删，但要在交付里点明"没有通用视觉能力被牺牲"。
- 文档里 `docs/TODO.md`/`CHANGELOG.md` 属历史记录，建议保留原文，仅功能描述类文档（README/AGENTS/功能清单）同步更新。