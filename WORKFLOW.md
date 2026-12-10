# 开发工作流

> 一条需求从「你说一句话」到「可验收」的完整闭环。
> **人读这份**；Claude 自动执行的验证细则在 skill `ui-verify`：
> 跨项目通用版在 `~/.claude/skills/ui-verify/SKILL.md`，本项目的参数版在 [.claude/skills/ui-verify/SKILL.md](./.claude/skills/ui-verify/SKILL.md)（项目级优先）。
> 配套：[AGENTS.md](./AGENTS.md)（仓库地图与红线）、[docs/CONVENTIONS.md](./docs/CONVENTIONS.md)（git 纪律）、[CLAUDE.md](./CLAUDE.md)（Claude 特有约定）。
>
> 本文是全仓通用的流程工具书，不属于 `docs/` 文档中心；若之后要并入，迁到 `docs/guide/` 并在 `docs/README.md` 登记即可。

## 一、总览

```
需求一句话
  ├─ 1 澄清       有歧义才问，一次问完
  ├─ 2 勘察       读 3~5 个同类文件，先摸清现状
  ├─ 3 方案       文件清单 / 风险点 / 待决策
  ├─ 4 实现       最小 diff，沿用所在目录的写法
  ├─ 5 静态检查   type-check / lint / build
  ├─ 6 运行时验证 起服务 + Playwright 实测 + 截图
  ├─ 7 自审       读自己的 diff，找回归
  └─ 8 交付       改动清单 / 自测步骤 / 回归面 / 技术债
```

一个需求 = 一个 `feat|fix` 分支 = 一个批次提交（细则见 CONVENTIONS.md）。
「实现完」不等于「做完」——**没有第 6 步的运行时证据，就不算验证过**。

## 二、八步各自在干什么

| #   | 步骤     | 产出物                                | 常见翻车                             |
| --- | -------- | ------------------------------------- | ------------------------------------ |
| 1   | 澄清     | 一句复述的需求 + 已确定的边界         | 边猜边写，写完发现方向错了           |
| 2   | 勘察     | 参照的 2~3 个同类文件路径 + 现状结论  | 不看现有写法，另起一套范式           |
| 3   | 方案     | 改哪些文件 / 每处改什么 / 风险 / 待决 | 直接开写，改到一半才发现要动公共组件 |
| 4   | 实现     | 完整文件或完整函数，不留 `...`        | 顺手重构无关代码，diff 失控          |
| 5   | 静态检查 | 命令输出全绿                          | 只跑了 type-check，lint 一堆错       |
| 6   | 运行时   | 截图 + 断言结果 + 网络/控制台证据     | 「应该没问题」——没跑过               |
| 7   | 自审     | 逐段读 diff 后的结论                  | 提交完才想起来有回归面没看           |
| 8   | 交付     | 改动清单 / 自测 / 回归面 / 技术债     | 只说「改好了」                       |

### 第 1 步：澄清

只在**真的分叉**时问：同一个需求能写出两种完全不同的实现、或落点位置影响很大。
问就一次问完（一次最多 4 个问题），不要来回挤牙膏。能靠读代码定下来的，不问。

### 第 2 步：勘察

先判断项目形态再定策略（老系统 vs 新系统，见全局提示词 A 段）。落到本仓库：

- 前端改动 → 先读 `apps/web/AGENTS.md`，再读 2~3 个同类页面/组件
- 后端改动 → 先读 `apps/server/AGENTS.md`，再读对应的 Controller/Service
- 任何改动 → 先看 `git log --oneline -10` 确认当前批次上下文

### 第 3 步：方案

方案必须含：**改哪些文件、每处改什么、风险点、待我决策项**。
涉及多文件、新增路由/菜单、发版相关的，先列方案等确认再动手。

### 第 4 步：实现

沿用现状优先。所在目录怎么写就怎么写，哪怕它不优雅。
最小 diff：不整文件格式化、不重排 import、不"优化"没让我优化的东西。

### 第 5 步：静态检查

| 改动范围 | 命令                                                              |
| -------- | ----------------------------------------------------------------- |
| web      | `npm --prefix apps/web run type-check && npm --prefix apps/web run lint` |
| agent    | `uv run ruff check . && uv run mypy app && uv run pytest`         |
| server   | `cd apps/server && ./mvnw -q -DskipTests compile`                 |
| 要发版   | 上面之外再跑一次 `npm --prefix apps/web run build`                 |

### 第 6 步：运行时验证

见下面第三节。**这是"实现"和"做完"的分界线。**

### 第 7 步：自审

`git diff` 逐段读一遍，回答三个问题：

1. 有没有改动超出需求范围的行？
2. 改动到的公共组件/工具/配置，调用方都还好吗？
3. 老数据、老调用方式、缓存、权限有没有被影响？

### 第 8 步：交付

固定四段：**改动清单 / 自测步骤 / 回归影响面 / 技术债清单**。
测试失败、步骤跳过、达到上限截断——都如实写出来，不粉饰。

## 三、运行时验证：Playwright 到底怎么用

### 3.1 能力从哪来

**不是往仓库里装 npm 包**，是 Claude Code 的 **MCP 服务**：`@playwright/mcp`，由 `npx` 拉起，和仓库依赖完全解耦。

本机当前配置在用户级 `~/.claude.json`：

```json
"playwright": {
  "type": "stdio",
  "command": "cmd",
  "args": ["/c", "npx", "@playwright/mcp@latest"]
}
```

要让**整个团队/换台机器**也能复现，在仓库根目录加一个 `.mcp.json`（项目级 MCP 配置，可入库），首次使用时 Claude Code 会提示批准。这是唯一需要"额外处理"的地方——包本身不用装。

### 3.2 可用的工具

| 工具                                          | 用途                                       |
| --------------------------------------------- | ------------------------------------------ |
| `browser_navigate`                            | 打开页面                                   |
| `browser_run_code_unsafe`                     | **主力**：写任意 Playwright 代码，拿到 `page` |
| `browser_evaluate`                            | 在页面里直接跑 JS，读计算样式/布局         |
| `browser_take_screenshot`                     | 截图（整页 / 指定元素 / `fullPage`）        |
| `browser_snapshot` / `browser_find`           | 取无障碍树，定位元素 ref                   |
| `browser_network_requests` / `_request`       | 看请求列表和单条请求的 header/body         |
| `browser_console_messages`                    | 抓控制台报错                               |
| `browser_tabs`                                | 新开隔离上下文（绕过 Service Worker 缓存） |

### 3.3 三个常用剧本

**A. 未登录也要打开登录后的页面（免登录实测）**

```js
async (page) => {
  await page.goto('http://localhost:13000/login', { waitUntil: 'domcontentloaded' })
  // 先塞假 token，再让应用重新启动
  await page.evaluate(() => {
    localStorage.setItem('lr:access-token', 'dev-fake-token')
    localStorage.setItem('lr:refresh-token', 'dev-fake-refresh')
  })
  // 拦业务接口兜底数据（注意：用 pathname 判断，别用 **/api/** 通配）
  await page.route(
    (u) => u.pathname.startsWith('/api/'),
    (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ code: 0, message: 'ok', data: { list: [], total: 0 } })
      })
  )
  await page.goto('http://localhost:13000/diary', { waitUntil: 'networkidle' })
  return await page.title()
}
```

**B. 视觉/交互断言（截图 + 布尔结果一起给）**

```js
async (page) => {
  const fab = page.locator('.scroll-top-fab')
  await page.evaluate(() => window.scrollTo(0, 1500))
  await page.waitForTimeout(300)
  const visibleAfterScroll = await fab.isVisible()
  await fab.click()
  await page.waitForTimeout(400) // 等 Transition 离场动画，别用 0ms 断言
  const hiddenAfterClick = await fab.isVisible()
  return { visibleAfterScroll, hiddenAfterClick }
}
```

**C. 网络/接口断言**

先 `browser_run_code_unsafe` 触发操作，再 `browser_network_requests` 看列表，挑中一条 `browser_network_request(index)` 看完整 header/body。
验证「列表走缩略图、点开加载原图」这类需求，就靠对比两次请求的 URL 参数。

### 3.4 四个必踩的坑

1. **路由通配符会误伤模块请求**
   `page.route('**/api/**')` 在 Vite dev 下会连 `/src/api/request.ts` 一起拦掉，页面直接白屏报 MIME 错。
   → 一律用 `(u) => u.pathname.startsWith('/api/')` 判断。

2. **Service Worker 缓存旧包**
   PWA 接入后，同源同端口可能被旧 precache 接管，你测的是上一版代码。
   → `browser_tabs({ action: 'new', isolatedContext: 'verify' })` 开隔离上下文。

3. **过渡动画没算进断言**
   `Transition` 的离场动画通常 200~400ms，点完立刻断言 `isVisible()` 必然错。
   → 断言"已消失"前 `waitForTimeout(400)`。

4. **截图产物污染工作区**
   `browser_take_screenshot` 默认落在工作区根目录（`page-{timestamp}.png`）。
   → 验证完手动删掉，别混进提交。

### 3.5 起服务与收尾

```bash
# dev server（vite 固定 13000）
npm --prefix apps/web run dev
# 验证 PWA / 构建产物时才用 preview（4173）
npm --prefix apps/web run build && npm --prefix apps/web run preview
```

- 动手前先确认端口没被别的进程占着（`netstat -ano | grep 13000`）——主仓库的 dev server 可能正在跑。
- 只杀自己起的进程；别人正在跑的不要碰。
- 验完删截图、停自己起的服务。

## 四、Skill / 文档 / 包，三者怎么选

| 你想让什么生效       | 该用什么                    | 放哪                                |
| -------------------- | --------------------------- | ----------------------------------- |
| 浏览器能跑起来       | MCP 服务（`@playwright/mcp`） | `~/.claude.json` 或仓库 `.mcp.json` |
| Claude 每次都按流程做 | **Skill**                   | 全局 `~/.claude/skills/<name>/`；项目级 `.claude/skills/<name>/` |
| 人想读懂/改流程      | 文档                        | 根目录或 `docs/`                    |
| 代码本身需要的能力   | npm 依赖                    | `apps/web/package.json`             |

结论：**截图能力靠 MCP（已具备，不用装包）；流程复用靠 Skill；给团队看靠这份文档。**
Skill 必须放在 `~/.claude/skills/`（全局，跨项目）或 `.claude/skills/`（项目级）下才会自动触发——放根目录不会生效，这是机制限制，不是风格选择。

## 五、一页速查

```bash
# 勘察
git log --oneline -10
# 静态检查
npm --prefix apps/web run type-check && npm --prefix apps/web run lint
# 起服务验证
npm --prefix apps/web run dev     # → http://localhost:13000
# 交付前
git diff --stat
```

> 记住顺序：**先方案后代码，先静态后动态，先自证后交付。**
