# lifeRecord 管理后台

基于 [vue-pure-admin](https://github.com/pure-admin/vue-pure-admin) 二次开发的后台管理端：Vue 3 · Element Plus · Vite · TypeScript · pnpm。

## 常用命令

| 命令             | 说明                                                           |
| ---------------- | -------------------------------------------------------------- |
| `pnpm install`   | 安装依赖（Node ≥ 22.22 · pnpm ≥ 11，preinstall 强制使用 pnpm） |
| `pnpm dev`       | 本地开发（端口 8848）                                          |
| `pnpm build`     | 生产构建 → `dist/`                                             |
| `pnpm typecheck` | vue-tsc 类型检查                                               |
| `pnpm lint`      | eslint + prettier + stylelint                                  |

## 环境配置

`.env` / `.env.development` / `.env.production` / `.env.staging` 控制各环境 API 地址；生产走 recordlife.top 同源反代 `/api`。

## 部署

构建产物为纯静态文件（`dist/`），由 nginx 托管并将 `/api` 反代到后端 8080。CI 见根目录 `.github/workflows/admin-ci.yml`。
