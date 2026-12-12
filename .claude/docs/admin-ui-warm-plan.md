# 后台 UI 全局升级方案 — 暖色动态主题 + 磨砂玻璃 + C 端美学 + dashboard 图表

> 本方案与设计规范同步沉淀在 `.claude/docs/`。设计美学规范见 [`.claude/docs/admin-design-language.md`](./admin-design-language.md)。

## Context（为什么做）

用户要对 `apps/admin` 后台做全局 UI 升级，核心诉求：

1. **色调偏暖**：参考 grtblog（https://github.com/grtsinry43/grtblog），暖橙调。
2. **色值不写死**：运行时从调色板生成，品牌色当参数传入，不在代码里写死 hex。
3. **磨砂玻璃质感**：grtblog 内容区那种毛玻璃/背景模糊效果，比纯色好看。
4. **面向 C 端的设计美学**：通透、轻盈、大圆角、留白，不是管理台密集表格感。
5. **dashboard 补图表**：挑观感好的 echarts，不限柱状。
6. **去冗余标题**：页面里已有顶栏面包屑，不要再出现「日记管理」这种页内 H1 重复标题。
7. **侧栏不要黑色**：现有 `--lr-rail: #141728` 深墨黑紫要换掉。
8. **统一间距/圆角/宽高**：间距与圆角要成体系，不要各页各写。

无现成 UI 稿。Pixso MCP 连接失败（`ECONNREFUSED`），但其本为设计稿查看工具、非生成引擎，跳过不影响出稿。

## 现状（勘察结论）

### 已有动态主题机制（复用，不重建）
`src/composables/useTheme.ts`：
- `THEME_PRESETS` 8 个预设色（默认 indigo `#4F46E5`）
- `hexToRgb`/`mixColor` 运行时生成 Element Plus 的 `light-N`/`dark-2` 色阶
- `applyTheme()` 把主色写进 `:root` 的 `--lr-primary`/`--lr-primary-soft`/`--lr-primary-strong` + 全套 `--el-color-primary*`，`localStorage("lr-theme")` 持久化
- 支持 light/dark/system + grey/weakness

**结论：动态引擎已具备，缺的是 design.scss 残留的写死色值绕过了它。**

### design.scss 写死的品牌色（动态化对象）
- L186-187 `.el-button` active `#3730a3`
- L372 `.lr-mark` 渐变 `linear-gradient(135deg,#4f46e5,#7c6cf2)`
- L584 `.lr-avatar` 渐变（同上）
- L1123 `.uc-hero` 渐变 `linear-gradient(132deg,#4f46e5,#6355ee,#8b7bf5)`
- 13 处 indigo rgb `rgb(79 70 229 / x%)` + 3 处 `rgb(99 102 241 / x%)`

### 侧栏色（要换掉的黑）
- L27 `--lr-rail: #141728`（深墨黑紫）、L28 `--lr-rail-2: #1b1e33`、L29 `--lr-rail-ink: #a9aec8`
- 深色块 L1762-1764 `--lr-rail: #0b0d14` 等

### 页内重复标题（要去掉）
18 个页面用 `<LrPage title="XX管理">` 在内容区渲染 H1，而顶栏 `.lr-crumb`（`lay-navbar/index.vue` L78-82）已显示当前页名（路由 `meta.title`）→ 重复。涉及：diary「日记管理」/ checkin「打卡管理」/ memorial「纪念日管理」/ knowledge / ledger / system 各页等。

### 图表现状
- echarts 6 已装；`plugins/echarts.ts` 注册 Pie/Bar/Line + Grid/Title/Legend/Tooltip/DataZoom/VisualMap + Canvas/SVG
- **`.vue` 零使用**（装了没用）
- dashboard 用纯 CSS `lr-pulse` 柱条画近 14 天活动；`@pureadmin/utils` 自带 `useECharts`
- 数据源 `DashboardStatsVO.dailyActivity[]`（近 14 天 date+diary+checkin+ledger 聚合）

⚠️ **并行冲突**：`refactor/remove-ledger` 正在删 ledger 相关（`ledgerCount`/`todayLedgerCount`/`dailyActivity.ledgerCount`/dashboard ledger 柱条与 ticker）。本轮 UI 改 dashboard **只加图表结构，ledger 数据点由该分支删**，规避冲突。

## 方案

### 分支与范围
- **新分支 `feat/admin-ui-warm`，从 `main` 迁出**
- 只改 `apps/admin`；与 `refactor/remove-ledger` 并行（文件几乎不重叠）

### A. 动态化 design.scss 残留硬编码
1. **渐变**（`.lr-mark`/`.lr-avatar`/`.uc-hero`）→ 基于 `var(--lr-primary)`，新增 `--lr-primary-glow`（`useTheme.applyTheme()` 运行时 `mixColor(primary,'#fff',0.25)` 生成）。
2. **indigo rgb（16 处）** → 改读 `--lr-primary-soft`/`--lr-primary`，删裸 rgb。
3. **`.el-button` active `#3730a3`** → 改读 `--el-color-primary-dark-2`。
4. 深色块里 `--lr-primary-soft`/`--lr-glow-a` 跟随主色。

### B. 暖色默认 + 保留主题切换
1. `DEFAULT_THEME.primary` → 琥珀 `#D97706` 系（实施后截图微调，可在 `#EA580C`/`#C2603F` 间）。
2. `THEME_PRESETS` 首位放 2-3 个暖色（焦橙/琥珀/陶土）+ 保留原 8 色。
3. 保留顶部主题切换键（运行时热切 + localStorage）。
4. `.app-user` glow 暖化加强（`--lr-glow-a` 跟随主色，`--lr-glow-b` 一并暖化）。

### C. 磨砂玻璃质感系统（核心视觉）
纯 CSS，无新依赖：
1. 新增玻璃 token `--lr-glass-panel`（半透明白 + `backdrop-filter: blur(16px) saturate(1.4)` + 细边框）。
2. `.lr-surface`/`.uc-card`/`.uc-hero` 从实心白升级为玻璃面板。
3. 背景加强暖色 radial-gradient 光晕，让玻璃透出暖色雾感。
4. 可读性兜底：玻璃面板文字深墨 + 面板足够不透明度（~80%）。
5. `@supports` 降级：不支持 `backdrop-filter` 回落半透明纯色。
6. 侧栏/表格/密集区**保持实色**（性能+信息密度）；现有 `.lr-topbar`/`.uc-topbar`/`.uc-account` 的 blur 统一到玻璃 token。

### D. 侧栏去黑 + 由品牌色动态派生
侧栏颜色**不指定任何固定色**，而是与品牌色一样**运行时由主色派生**（换主题色时侧栏自动跟随，与 grtblog 一致）：
1. 不再用固定的 `--lr-rail: #141728`。新增派生 token：`--lr-rail-bg` = 由 `--lr-primary` 与背景色按比例混合（如 `mixColor(primary, pageBg, 0.94)` 得到极淡的主色染色面），深色模式按 dark 混合。全部由 `useTheme.applyTheme()` 运行时算出，主色一变侧栏跟着变。
2. 观感倾向**通透的浅色染色玻璃**（叠 `backdrop-filter`），与 C 端通透感一致；深色模式派生深暖调，不写死。
3. nav item 选中态用 `--lr-primary-soft` 底 + 左侧主色细标（已走 token）。
4. item 间距/圆角/宽高统一到全局间距体系。
5. **原则：侧栏不出现任何与主色无关的固定色**——它是主色的低饱和派生面。

### E. 去除页内重复标题
1. **列表页**（diary/checkin/memorial/knowledge/ledger/system 各页）：去掉 `<LrPage title="XX管理">` 的 H1——顶栏面包屑已够。`LrPage` 组件改为 `title` 可选，不传则不渲染 H1 块；页面 actions（刷新/新建按钮）保留。
2. **dashboard**：保留「记录总览」作为落地页标题（首页无面包屑上下文），或改为轻量问候语。
3. **详情/编辑页**（如 `文档 · xxx`）：保留动态标题（面包屑只有「知识库」，详情名有价值）。
4. 实施时逐页确认，不搞一刀切。

### F. 统一间距 / 圆角 / 宽高体系
在 design.scss 沉淀一套尺度 token（写进美学规范）：
- **间距**：4 基准的倍数（4/8/12/16/24/32/48），页面 padding、卡片 padding、gap 统一取值，不各写 `13px`/`15px`。
- **圆角**：`--lr-radius-sm 10` / `--lr-radius 14` / `--lr-radius-lg 18` / 胶囊 999，卡片统一走 token。
- **控件高**：按钮/输入统一高（32/36），侧栏 item 40、窄栏折叠 72、侧栏展开 236。
- **字阶**：页内标题去掉后，保留 section 标题 15-16px、正文 14、辅助 12-13。

### G. dashboard 图表（不限类型，挑好看）
1. **近 14 天活动 → 平滑面积折线图**（diary/checkin 平滑曲线 + 渐变填充，比柱条精致）。
2. **模块总量占比 → 环形图/玫瑰图**（带中心数字，观感现代，配色取 `MODULE_COLORS`）。
3. 数据全来自现有 `getDashboardStats()`，**无需后端改动**。
4. 超出注册类型（饼/柱/线）则 `plugins/echarts.ts` 按需补注册。
5. 图表配色读 `MODULE_COLORS`/`--lr-*`，深色跟随（theme 切换重绘）。
6. ledger 数据点保留结构，由 remove 分支删。

### H. 颜色配置集中化 + 三层解耦（代码结构）
目标：**所有颜色相关能抽出的都抽成配置，代码里不写死；一套默认 config，其余靠切换；组件与实现解耦，耦合度低。**

**三层结构：**

1. **配置层（数据）— 唯一默认来源**
   - 新增 `src/config/theme.ts`：集中定义默认主题配置 + 预设 + 派生规则参数。
     - `DEFAULT_THEME`（mode / primary / grey / weak）
     - `THEME_PRESETS`（预设色板：暖色系为首 + 保留冷色）
     - `deriveRules`（主色如何派生 rail-bg / glow / glass 等：混合目标色与权重，纯参数）
   - 中性色、语义色、模块色、玻璃参数等**所有色值常量**集中在此（或拆 `src/config/colors.ts`），不散落。
   - `useTheme.ts` 的预设/默认值从此处 import，不再内联。

2. **派生层（引擎）— 纯函数，无 UI 依赖**
   - `useTheme.ts` 只做：读配置 → 用 `hexToRgb`/`mixColor` 算派生色 → 写入 CSS 变量 → 持久化。
   - 派生逻辑是纯函数，可单测，不 import 任何组件。

3. **表现层（组件）— 只认 CSS 变量契约**
   - 组件样式只读 `--lr-*` / `--el-*` 变量，**不 import 配置、不写 hex、不碰 useTheme 内部**。
   - 换主题 = 换变量值，组件零改动。这是解耦的关键：组件与"用什么色"完全无关。

**契约**：`design.scss` 的 `:root` 定义全部 `--lr-*` 变量的**默认值**（静态兜底），`useTheme` 运行时覆盖。即"无 JS 也能看，有 JS 就动态"。

**切换机制**：默认配置写死在 `config/theme.ts`（唯一来源），切换器只改 `state.primary/mode` → 派生层重算 → 变量更新 → 组件自动跟随。**任何一处都没有第二份颜色定义。**

**文件落点**：
| 文件 | 角色 |
|---|---|
| `src/config/theme.ts`（新增） | 配置层：默认值 + 预设 + 派生规则参数 |
| `src/composables/useTheme.ts` | 派生层：从 config 读、算、写变量、持久化 |
| `src/style/design.scss` | 契约层：`:root` 变量默认值 + 组件样式读变量 |
| 各组件 `.vue` | 表现层：只读 CSS 变量 |

### 文件改动清单
| 文件 | 改动 |
|---|---|
| `src/config/theme.ts`（新增） | H 配置层：默认值 + 预设 + 派生规则参数，所有色值常量集中 |
| `src/composables/useTheme.ts` | H/B 派生层：从 config 读、算派生色、写变量；暖色默认 + `--lr-primary-glow` + 侧栏派生 |
| `src/style/design.scss` | A 动态化 + C 玻璃 token + D 侧栏派生变量 + F 间距圆角 token + H 契约层默认值 |
| `src/components/lr/LrPage.vue` | E title 改可选，不传不渲染 H1 |
| 各列表页 `.vue`（约 13 个） | E 去掉 `title="XX管理"`，保留 actions |
| `src/views/dashboard/index.vue` | G lr-pulse → 面积折线 + 环形占比 |
| `src/plugins/echarts.ts` | G 若需补注册图表类型 |
| （可能）`src/components/lr/LrChart.vue` | G echarts 薄封装（多处才抽） |
| `.claude/docs/admin-design-language.md` | 沉淀设计美学规范 |

不改：模块色（moduleColor.ts）、业务逻辑、后端 Java。

## Verification
1. `cd apps/admin && pnpm typecheck` 通过；`pnpm build` 通过
2. Playwright 实测（截图归档 `apps/admin/docs/ui-screenshots/<模块>/`）：
   - dashboard 面积折线 + 环形占比正常，tooltip/legend 工作
   - 切主题色（暖→靛蓝→翡翠）全端品牌色跟随（logo/avatar/hero 渐变/按钮/聚焦环/选中态）
   - 磨砂玻璃面板生效（背后透暖色雾感），`@supports` 降级正常
   - 侧栏非黑色、暖调；页面无重复 H1 标题
   - 深色模式正常；刷新主题持久化
3. 回归：日记/打卡/纪念日/知识库/系统各页视觉协调，间距圆角统一

## 待确认
- 暖色起点 `#D97706`，实施后截图确认，可微调 `#EA580C`/`#C2603F`
- 侧栏倾向：浅色玻璃 vs 暖调深色（实施时两版截图给你选）
