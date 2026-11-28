# apps/admin — 管理后台

> Vue 3 · Element Plus · vue-pure-admin 7.0.0 定制。面向管理员：AI 供应商配置、业务数据管理、系统设置。

## 快速开始

```bash
pnpm install
pnpm dev             # 本地开发（登录预填本地保留，不入库）
pnpm typecheck       # vue-tsc，改完必跑
pnpm build           # 生产构建（.env.production）
```

部署：`dist/` 由 edge-nginx 托管在 `/admin/`（生产 = https://recordlife.top/admin/）。

## 目录结构（vue-pure-admin 标准）

```
apps/admin/src/
├── api/              # 请求封装层
│   ├── ai-provider/  # AI 供应商/用户绑定供应商管理
│   ├── business/     # 业务数据管理（日记/账单等）
│   ├── dashboard/ checkin/ diary/ knowledge/ ledger/ memorial/ routes/
│   ├── system/       # 管理员/角色/权限
│   ├── upload/ user/
├── views/
│   ├── ai-provider/  # 供应商配置页
│   ├── business/     # 业务数据页
│   ├── system/       # 系统管理
│   ├── dashboard/ account-settings/ auth/ login/ error/ empty/
├── components/ composables/ config/ directives/
├── layout/ plugins/ router/ store/ style/ utils/
```

## 约定

- 菜单/路由走后端动态下发（routes API）+ 前端兜底静态路由；新增页面挂菜单见 add-fastsun-menu skill 流程。
- 请求走 `src/api/*` 封装；登录 token 由 pure-admin auth 模块管理。
- bootstrap-admin 账号用 env（`BOOTSTRAP_ADMIN_USERNAME/PASSWORD`），代码不预置。
- **skip-worktree**：登录页预填凭据本地保留，永不提交。
- 样式跟 Element Plus 主题 + pure-admin 暗色变量，不引入 Vant。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)。
