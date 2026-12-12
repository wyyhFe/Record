# 后台设计美学规范（lifeRecord admin）

> 沉淀自 2026-12 的 UI 全局升级。以后所有 `apps/admin` 的界面改动都对照本规范。
> 配套实施方案见 [`admin-ui-warm-plan.md`](./admin-ui-warm-plan.md)；设计 token 唯一来源是 `apps/admin/src/style/design.scss`，运行时主题引擎是 `src/composables/useTheme.ts`。

## 1. 总原则

1. **面向 C 端的设计美学**：后台也要通透、轻盈、有呼吸感——大圆角、充足留白、柔和阴影、克制的信息密度。**不做**密集表格堆砌、生硬分割线、纯黑重色。
2. **色值不写死**：一切品牌色/主色走 CSS 变量 + `useTheme` 运行时注入。代码里不出现裸 `#4f46e5` / `rgb(79 70 229)` 之类的品牌色 hex。换主题色时全端必须自动跟随。
3. **token 优先**：颜色、间距、圆角、阴影、字阶都读 `--lr-*` token，页面里不另起一套。
4. **暖调为底**：默认暖色（琥珀/焦橙），冷色是可选主题，不是默认。

## 2. 颜色

### 品牌色（运行时可变）
- 默认暖色：琥珀 `#D97706` 系（可变，通过主题切换器换）。
- 派生色由 `useTheme.applyTheme()` 运行时生成：`--lr-primary`（主色）、`--lr-primary-soft`（半透明软底）、`--lr-primary-strong`（按压深阶）、`--lr-primary-glow`（渐变亮阶）、`--el-color-primary*`（Element Plus 色阶）。
- **禁止**在组件里写死品牌色。需要主色渐变用 `linear-gradient(135deg, var(--lr-primary), var(--lr-primary-glow))`。

### 语义色（固定，不随主题变）
- 成功 `#0e9f6e`、警告 `#d97706`、危险 `#e5484d`、信息 `#0ea5e9`。

### 模块标识色（固定，各模块不同）
- 日记 indigo / 打卡 琥珀 / 纪念日 粉 / 知识库 蓝 / AI 紫…（`utils/moduleColor.ts` 的 `MODULE_COLORS`）。这些是**模块辨识**用，本就该彼此区分，不纳入主题切换。

### 中性色 / 背景
- **浅色模式纸面**：页面底 `#F8F8F8`（`--lr-page`），内容区域 `#F6F5F6`（半透明玻璃面板 `rgb(246 245 246 / 94%)` + `backdrop-filter` + 极淡 SVG 噪点纸纹 `--lr-paper-noise`，纸张磨砂感）；描边中性灰 `--lr-line`。
- 预设主题色 6 个：靛蓝 / 石墨 / 紫罗兰 / 朱砂 / 琥珀（默认）/ 青蓝；不要玫红、翡翠这类跳脱色。
- 文字墨阶 `--lr-ink`（主）/`--lr-ink-2`（次）/`--lr-ink-3`（弱）/`--lr-ink-4`（最弱）。
- **深色模式**：`html.dark` 覆盖同一套 token，组件只读 token，不写两套样式。

## 3. 磨砂玻璃（Glass）

- 内容卡片、hero、顶栏用**毛玻璃面板**：半透明面 + `backdrop-filter: blur(16px) saturate(1.4)` + 细边框 + 柔和阴影（`--lr-glass-panel`）。
- 磨砂要好看，**背后必须有色彩层次**：页面背景放暖色 radial-gradient 光晕，玻璃才透出暖雾感而非死白。
- **可读性兜底**：玻璃面板不透明度足够（~80%），文字用深墨色，别透到看不清。
- **性能与降级**：`backdrop-filter` 有开销，用 `@supports` 降级（不支持回落半透明纯色）；侧栏/表格等密集区保持实色。

## 4. 布局与间距

### 间距（4 基准倍数，统一取值）
`4 / 8 / 12 / 16 / 24 / 32 / 48`。页面 padding、卡片 padding、元素 gap 一律取这些值，不写 `13px`/`15px` 这类随手值。

### 圆角（走 token）
`--lr-radius-sm: 10px` / `--lr-radius: 14px` / `--lr-radius-lg: 18px` / 胶囊 `999px`。
- 卡片：`--lr-radius`（C 端可到 `--lr-radius-lg`）
- 按钮：管理台 9-10px、C 端胶囊 999
- 输入框：`--el-border-radius-base`

### 控件尺寸
- 按钮/输入统一高（32 / 36 二档）
- 侧栏 item 高 40、窄栏折叠 72px、侧栏展开 236px
- 头像 28-30px、图标 16-18px

### 字阶
- 页面/section 标题 15-16px、正文 14px、辅助说明 12-13px、数字 `tabular-nums`。

## 5. 主题切换交互

- 顶栏「主题模式」按钮固定在**通知铃铛左侧**：**单击直接切换浅色/深色**（无下拉），图标随当前模式显示太阳/月亮；设置抽屉内不放主题模式。
- 切换用浏览器原生 View Transitions（`document.startViewTransition`）+ 以点击位置为圆心的 `clip-path: circle()` 扩散动画（~420ms）；`prefers-reduced-motion` 或不支持时直接切换。
- 全局样式在 `design.scss` 的 `::view-transition-old/new(root) { animation: none }`，动画由 `useTheme.setModeAnimated()` 驱动。
- **侧栏不跟主题色**：固定纸面灰 浅色 `#F8F8F8` / 深色 `#1A1A1C`（`--lr-rail-bg`），与页面底同色、靠细描边分隔。

## 6. 侧栏

- **颜色由主色动态派生，不指定固定色**。侧栏背景不是写死的深墨/黑（旧 `#141728` 弃用），也不是某个指定暖色——而是运行时从 `--lr-primary` 与背景色按比例混合派生出的低饱和染色面（`--lr-rail-bg`，由 `useTheme` 算）。换主题色时侧栏自动跟随，与 grtblog 一致。
- 观感倾向通透的浅色染色玻璃（叠 `backdrop-filter`），深色模式派生深暖调，都不写死。
- item 间距、圆角、选中态统一走全局 token；选中态用 `--lr-primary-soft` 底 + 左侧主色细标。
- 折叠态图标居中，悬停浮出菜单名（沿用现有行为）。
- **检查**：侧栏里不出现与主色无关的固定 hex。

## 7. 页面标题规则（重要）

- **列表页不要页内大标题**：顶栏面包屑（`.lr-crumb`）已显示当前页名，内容区不再渲染「日记管理」「打卡管理」这种重复 H1。`LrPage` 的 `title` 改为可选，不传不渲染标题块。
- **保留**：页面右上角的操作按钮（刷新/新建等）仍放 `#actions` 插槽。
- **详情/编辑页保留动态标题**（如「文档 · xxx」）——面包屑只有「知识库」，详情名有价值。
- **落地页**（dashboard）可保留一个轻量标题或问候语，因为它没有面包屑上下文。

## 8. 图表（echarts）

- 优先观感好的类型：趋势用**平滑面积折线**（渐变填充），占比用**环形/玫瑰图**（带中心数字），少用生硬柱条。
- 配色取 `MODULE_COLORS` / `--lr-*` token，深色模式跟随（theme 切换重绘）。
- 图表容器走玻璃卡片风格，与内容面板一致。

## 9. 代码结构：颜色配置三层（解耦）

颜色相关的一切集中管理，组件与"用什么色"解耦：

| 层 | 文件 | 职责 |
|---|---|---|
| **配置层** | `src/config/theme.ts` | 唯一默认来源：`DEFAULT_THEME` + `THEME_PRESETS` + 派生规则参数 + 所有色值常量 |
| **派生层** | `src/composables/useTheme.ts` | 纯函数引擎：读 config → `hexToRgb`/`mixColor` 算派生色 → 写 CSS 变量 → 持久化。不依赖 UI |
| **契约层** | `src/style/design.scss` | `:root` 定义所有 `--lr-*` 变量默认值（静态兜底）+ 组件样式只读变量 |
| **表现层** | 各 `.vue` | 只读 CSS 变量，不 import 配置、不写 hex、不碰 useTheme 内部 |

规则：
- **不写死**：组件里不出现颜色 hex，一律读 `--lr-*`/`--el-*`。
- **不重复定义**：颜色只有一个来源（config），design.scss 只放"无 JS 时的静态默认"，运行时由 useTheme 覆盖。
- **切换只改状态**：切换器改 `state.primary/mode` → 引擎重算 → 变量更新 → 组件自动跟随，组件零改动。
- **可测试**：派生是纯函数，能单测。

## 检查清单（每次改后台 UI 过一遍）

- [ ] 没有写死的品牌色 hex（grep `#4f46e5`/`rgb(79 70 229)` 应为 0）
- [ ] 间距/圆角取 token 尺度，没有随手像素
- [ ] 卡片/hero 是玻璃面板，背后有暖色光晕可透
- [ ] 列表页没有重复的大标题
- [ ] 侧栏不是黑色
- [ ] 切主题色全端跟随、深色模式正常、刷新持久化
- [ ] `pnpm typecheck` + `pnpm build` 通过
