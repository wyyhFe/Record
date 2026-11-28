# apps/admin/AGENTS.md — 管理后台（AI 代理细则）

> 通用规则、红线、命令速查在根 [AGENTS.md](../../AGENTS.md)；本文件只放 admin 特有的内容。

## 改代码前

- **框架是 vue-pure-admin 7.0.0**：路由/菜单/权限/布局复用其体系，别自造；新增页面模式 = `views/<域>/index.vue` + `api/<域>.ts` + 路由配置（后端动态下发或静态兜底）。
- **菜单挂载**：新增页面要挂侧栏时走菜单接口（流程见 add-fastsun-menu skill：先列字段清单待确认，再 save，生成 viewOption）。
- **AI 供应商配置页**（views/ai-provider/）：字段与 agent 侧 `provider_schemas.py` / Java `biz_ai_provider` 表对齐；is_default 唯一性在后端保证。
- **skip-worktree**：登录页预填凭据与 `application.yaml` 类似，本地保留永不提交（改完 `git status` 应无此文件）。
- **请求封装**：走 `src/utils/http`（pure-admin 封装），不在组件里裸写 axios。

## 验证

```bash
pnpm typecheck   # vue-tsc 全量
```

本地 dev 用 pnpm（Node ≥18）；登录账号 bootstrap env 注入（`BOOTSTRAP_ADMIN_USERNAME/PASSWORD`）。
