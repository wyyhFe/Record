# lifeRecord-desktop

lifeRecord 桌面端：Vue 3 + Vite + Tailwind v4 + Electron。

- 设计稿：`_design/designs/pc/`（1440×900 画布，35 帧已排布到 Pixso）
- 设计系统：`src/styles/app.css`（单一 indigo token 源，颜色全走 CSS 变量，无硬编码）
- 布局壳：`src/components/layout/AppShell.vue`（44px 标题栏 + 64px 图标侧边栏 + 内容区）
- 页面：`src/views/`（35 个路由页，全部 Vant 无关——桌面版式用组件 + Tailwind 类实现）

## 启动

```bash
npm install          # 依赖（Electron 二进制走淘宝镜像，见 .npmrc）
npm run dev          # 仅浏览器预览（vite，端口 5174，/api 代理到 http://127.0.0.1:8080）
npm run dev:electron # Electron 开发态（vite + electron 并行，HMR 生效）
```

## 打包

```bash
npm run dist         # type-check + vite build + electron-builder → release/
```

> 注意：Windows 下 `ELECTRON_RUN_AS_NODE=1` 若已在系统环境变量中，
> 会让 Electron 以纯 Node 模式运行（`require('electron')` 返回路径字符串）。
> 本仓用 `electron/launch.cjs` 启动 Electron，会**彻底删除**该变量再启动
> （赋空字符串无效，Electron 只检查变量是否存在）。

## 生产 API 地址

- 生产态：`electron/launch.cjs` 内置静态服务器托管 `dist/`（`http://127.0.0.1:5175`），
  `src/config/env.ts` 检测到 `window.desktopWindow` 后把 API 指向 `http://127.0.0.1:8080/api`。
- `src/config/env.ts` 自动检测 Electron 环境（`window.desktopWindow` 存在），将 API 指向 `http://127.0.0.1:8080/api`。
- 后端 CORS 已允许 `http://127.0.0.1:*`（`SecurityConfig.corsConfigurationSource`），无需改动后端。
