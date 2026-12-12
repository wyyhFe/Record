---
name: ui-verify
description: 用 Playwright MCP 在真实浏览器里验证 apps/web 的改动 —— 起 vite(13000)、绕开登录、断言 DOM/交互/网络/视觉、截图留证。当用户说"验证一下""跑起来看看""截个图""实测""确认页面没问题"，或改完 web 端页面/组件需要自证时使用。
---

# UI 验证（lifeRecord / apps/web）

通用方法与四个坑见全局 skill `~/.claude/skills/ui-verify/SKILL.md`；本文件只放本项目的具体参数。

"实现完"不等于"做完"。没有运行时证据就不算验证过。

## 本项目参数

| 项       | 值                                                                              |
| -------- | ------------------------------------------------------------------------------- |
| dev 命令 | `npm --prefix apps/web run dev` → `http://localhost:13000`（vite 固定端口）     |
| preview  | `npm --prefix apps/web run build && npm --prefix apps/web run preview` → `4173` |
| token 键 | `lr:access-token` / `lr:refresh-token`（`src/utils/token-storage.ts`）          |
| 接口前缀 | `/api/`；成功约定 `code === 0`，否则抛 `ApiError`                               |
| 静态检查 | `npm --prefix apps/web run type-check && npm --prefix apps/web run lint`        |

## 起服务

```bash
# 先看端口有没有被占——主仓库的 dev server 可能正开着，别杀别人的
netstat -ano | grep 13000
npm --prefix apps/web run dev
```

## 配方 A：未登录也要打开登录后的页面

```js
async (page) => {
  await page.goto('http://localhost:13000/login', { waitUntil: 'domcontentloaded' });
  await page.evaluate(() => {
    localStorage.setItem('lr:access-token', 'dev-fake-token');
    localStorage.setItem('lr:refresh-token', 'dev-fake-refresh');
  });
  await page.route(
    (u) => u.pathname.startsWith('/api/'), // 必须用 pathname，见坑 1
    (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ code: 0, message: 'ok', data: { list: [], total: 0 } }),
      }),
  );
  await page.goto('http://localhost:13000/diary', { waitUntil: 'networkidle' });
  return await page.title();
};
```

## 配方 B：视觉 / 交互断言

```js
async (page) => {
  const fab = page.locator('.scroll-top-fab');
  await page.evaluate(() => window.scrollTo(0, 1500));
  await page.waitForTimeout(300);
  const visibleAfterScroll = await fab.isVisible();
  await fab.click();
  await page.waitForTimeout(400); // 等 Transition 离场，见坑 3
  const hiddenAfterClick = await fab.isVisible();
  return { visibleAfterScroll, hiddenAfterClick };
};
```

## 配方 C：网络 / 接口断言

`browser_network_requests` 看列表 → `browser_network_request(index)` 看单条。
验证图片链路就对比请求 URL 里有没有 `x-oss-process`。

## 本项目的两个额外注意

1. **PWA 会缓存旧包**：验证构建产物时用 `browser_tabs({action:'new', isolatedContext:'verify'})` 开隔离上下文，否则测的是上一版。
2. **公开页要匿名测**：`/discover/user-profile/:id` 带了 `meta.public`，测的时候别注 token，确认只有 `/api/users/public/*`、`/api/diaries/public/*` 会被调用。

## 截图归档（按模块，生成到项目目录）

UI 审查的截图是**交付物，要保留**，不是临时文件——统一按「端 + 模块」归档到项目目录，方便对照评审（**截图不入版本库**，已在 `.gitignore` 里忽略 `apps/*/docs/ui-screenshots/`）：

| 端              | 截图根目录                        | 示例                                                 |
| --------------- | --------------------------------- | ---------------------------------------------------- |
| web（H5）       | `apps/web/docs/ui-screenshots/`   | `apps/web/docs/ui-screenshots/ledger/index.png`      |
| admin（管理台） | `apps/admin/docs/ui-screenshots/` | `apps/admin/docs/ui-screenshots/dashboard/index.png` |

规则：

1. **按模块建文件夹**：每个被验证的功能模块一个子目录，命名用模块名（与路由/视图目录一致，如 `ledger` / `dashboard` / `diary`）。
2. **截图生成到该模块目录下**：`browser_take_screenshot` 传 `filename` 时给**相对该端截图根目录**的路径，例如 `apps/web/docs/ui-screenshots/<模块>/index.png`；同模块多视角用 `index` / `detail` / `empty` / `dark` 等区分。
3. **只留截图**：不要往 Playwright MCP 的输出里写 `.log` / `.yml` / `.json` 之类的旁证文件，审查证据只留 `.png` 截图；接口/DOM 断言结论写在交付说明里，不落盘。
4. **保留不删、但不入库**：截图作为 UI 审查留证保留在本机；目录已被 `.gitignore` 忽略（`apps/*/docs/ui-screenshots/`），不要 `git add -f` 提交进去。

## 收尾清单

- [ ] 断言有明确结论（通过 / 不通过 / 未覆盖）
- [ ] 截图已按「端 + 模块」归档到 `apps/<端>/docs/ui-screenshots/<模块>/`（是交付物，**保留**，不要删）
- [ ] 没有往 Playwright MCP 输出里写 `.log` / `.yml` / `.json` 旁证文件
- [ ] 自己起的服务已停
- [ ] 失败项如实写进交付说明
