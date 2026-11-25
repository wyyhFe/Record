# lifeRecord-web

lifeRecord H5 用户端：Vue 3 + Vite + Vue Router + Pinia + Vant 4 + TypeScript。

> 业务路由排期见 `apps/server/docs/01-改动清单.md`，认证契约见 `apps/server/docs/02-认证契约.md`。

## 快速开始

```bash
npm install          # Node >= 22.22
npm run dev          # 开发服务 http://localhost:13000，/api 代理到 127.0.0.1:18080
npm run type-check   # vue-tsc --noEmit
npm run build        # 类型检查 + 产物构建（dist/）
npm run preview      # 本地预览构建产物
```

## 目录结构

```
src/
├── api/            # 请求层：request.ts（axios + 401 单飞刷新 + ApiError）+ 各模块 API
├── config/         # 运行配置（env）
├── router/         # 路由 + 登录守卫（路由图注释中含全量 31 条路由规划）
├── stores/         # Pinia（auth：token 镜像 + 档案）
├── styles/         # tokens.scss（Warm Modern clay 主题移植）+ global.scss
├── types/          # 后端契约类型（ApiResponse / AuthTokenVO / AccountProfile）
├── utils/          # token-storage / device（deviceId 多端会话标识）
└── views/          # 页面（auth/login 已实现；其余页面按排期开发）
```

## 认证契约（当前状态）

- 信封：`{ code, message, data, timestamp }`，`code=0` 成功；业务失败抛 `ApiError`
- 登录：`POST /auth/phone-login { phone, password }` → `AuthTokenVO`
- 刷新：`POST /auth/refresh { refreshToken }`（HTTP 401 时单飞静默续签重试一次）
- 待办（待 `apps/server/docs/02-认证契约.md` 定稿后对齐）：refresh/logout 补 `deviceId`、`/auth/me` 出参 VO、`requirePasswordChange` 引导改密

## 主题

CSS 变量全部走 `src/styles/tokens.scss`（Warm Modern clay 主题，rpx→px 减半）；
禁止硬编码 hex；Vant 组件色通过 `--van-primary-color` 等映射到项目 token。
