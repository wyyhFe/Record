# apps/admin — 管理后台

> Vue 3 · Element Plus · vue-pure-admin 7.0.0 定制。同一登录入口、两套排版：管理台（业务数据/运营/系统）+ C 端（今天/日记/打卡/纪念日/足迹）。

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
├── api/              # 请求封装层（admin / system / diary / checkin / memorial / tags / reminder / ai ...）
├── views/
│   ├── business/     # 管理台业务页（日记/打卡/纪念日/知识库/回收站/标签库/提醒/AI 供应商）
│   ├── user-center/  # C 端形态（今天/日记/打卡/纪念日/知识库/足迹）
│   ├── dashboard/ auth/ error/ empty/ explore/
│   ├── diary-editor/ diary-detail/ checkin-editor/ memorial-editor/
├── layout/
│   ├── admin/AdminShell.vue   # 管理台壳层（深墨侧栏 + 表格工作台）
│   ├── user/UserShell.vue     # C 端壳层（左侧窄栏 + 底部快捷操作）
│   └── components/lay-*       # 两套壳层共用（顶栏/侧栏/页签/搜索/通知/主题）
├── components/ composables/ config/
├── router/ store/ style/ utils/
```

## 页面地图

**管理台**

| 路由                                                       | 页面                                          |
| ---------------------------------------------------------- | --------------------------------------------- |
| `/dashboard`                                               | 仪表盘（总账统计 + 14 天活动缎带 + 快捷入口） |
| `/diary/list` · `/diary/edit`                              | 日记列表 / 编辑（跨账号，`?accountId=`）      |
| `/checkin/list` · `/checkin/edit`                          | 打卡任务与记录                                |
| `/memorial/list` · `/memorial/edit`                        | 纪念日                                        |
| `/knowledge/list` · `/knowledge/rag` · `/knowledge/detail` | 知识库 / RAG 分析 / 文档管理                  |
| `/ai/providers`                                            | AI 模型供应商                                 |
| `/ops/recycle` · `/ops/tags` · `/ops/reminder`             | 回收站 / 标签库 / 提醒与通知                  |
| `/system/menu` · `/system/user` · `/system/config`         | 菜单 / 用户 / 站点配置                        |

**C 端（`layout=user`）**

| 路由                                                    | 页面                           |
| ------------------------------------------------------- | ------------------------------ |
| `/me/home`                                              | 今天（最近日记、打卡、纪念日） |
| `/me/diary` · `/me/diary/edit` · `/me/diary/detail/:id` | 日记                           |
| `/me/checkin` · `/me/checkin/edit`                      | 打卡                           |
| `/me/memorial` · `/me/memorial/edit`                    | 纪念日                         |
| `/me/knowledge`                                         | 知识库                         |
| `/me/footprint`                                         | 足迹                           |
| `/explore`                                              | 公开日记（免登录）             |

> 待补：标签管理、我的勋章、打卡记录日明细/补卡、那年今日首页块、日记互动、生活周报。

## 约定

- **权限模型**：`sys_account.is_admin=1` 可见全部菜单；普通用户 = C 端菜单全量 + `sys_account_menu` 逐账号分配的管理台菜单。`sys_role` / 按钮权限 / `v-perms` 已退役。
- 菜单/路由走后端 `sys_menu` 动态下发；新增页面要同步菜单（新库改 `V1__baseline.sql`，存量库另出幂等 SQL）。
- 请求走 `src/api/*` 封装；登录 token 由 pure-admin auth 模块管理。
- 管理员账号用 `BOOTSTRAP_ADMIN_USERNAME/PASSWORD` 或 `app.security.admin-phone` 引导，代码不预置。
- **skip-worktree**：登录页预填凭据本地保留，永不提交。
- 设计系统唯一来源：`src/style/design.scss`（暖色主题 / 磨砂 / 模块色）；不引入 Vant。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)。
