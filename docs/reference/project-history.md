---
title: 项目沿革与重构记录
type: reference
status: Living
owner: wyh
created: 2026-11-23
updated: 2026-12-12
summary: lifeRecord 从立项到当前的重构/方向调整时间线，记录每个节点的目标、动作与结果
scope: [apps/server, apps/agent, apps/web, apps/admin]
repos: [Record]
related: [product-direction.md]
---

# 项目沿革与重构记录

> 本文是**人工维护的项目历史**，记录立项至今的重大重构与方向调整。
> 发布级明细（每个版本的 feat/fix 提交）见根目录 [`CHANGELOG.md`](../../CHANGELOG.md)，该文件由 semantic-release 自动生成，不要手工改。

## 总览

| 项                | 数量                                   |
| ----------------- | -------------------------------------- |
| 立项              | 2026-11-23                             |
| 重大重构/方向调整 | 10 次                                  |
| 已发布版本        | v1.0.0 → v1.4.0（12 个 tag）           |
| 当前形态          | 单仓四端：server / agent / web / admin |

## 时间线

| #   | 时间       | 节点           | 做了什么                                                                                                       | 关键提交 / 版本                     |
| --- | ---------- | -------------- | -------------------------------------------------------------------------------------------------------------- | ----------------------------------- |
| 0   | 2026-11-23 | 立项           | 初始化 monorepo；建立 gitmoji + Conventional Commits、CI、依赖升级流程                                         | `375bfb4` · v1.0.0                  |
| 1   | 2026-11-24 | 端收敛         | 移除 desktop 桌面端与 bill-mail 邮箱导入，收敛为 server/web/admin 三端；次日 AI 域分割加入 agent，形成四端格局 | `6a976b5` `516c107` · v1.0.1        |
| 2   | 2026-11-25 | AI 域分割      | Java 内的 AI / 知识库整体迁到 Python agent，七步完成域分割；前端切 `/agent`                                    | `b9c3c19`→`8880d5c` · v1.1.0        |
| 3   | 2026-11-27 | Agent 化       | LangGraph 图骨架、工具层、tool_call/tool_result SSE 帧、前端确认卡、Markdown 渲染；期间完成 Docker/CI 稳定化   | `ce35b64`→`4e61b03` · v1.1.1~v1.3.0 |
| 4   | 2026-11-28 | 文档与代理体系 | docs 中心、AGENTS/CLAUDE、spec/adr/tasks 模板与写作纪律；生产配置改环境变量                                    | `a291771` `7fda2bd` `99276fd`       |
| 5   | 2026-12-10 | Admin 双形态   | 管理台 + C 端两套壳层；站点配置、SSE 通知、Markdown、LrTable、独立编辑页；移除 i18n                            | `ab2575a`→`322f6b4`                 |
| 6   | 2026-12-11 | C 端体验       | 足迹地图重做、前台外壳、头像弹窗、登录设备 IP/UA、时间线与 Markdown 编辑器                                     | `acb27c7` `aac02c9` `91120d0`       |
| 7   | 2026-12-12 | 旧业务下线     | 已下线业务模块整体移除                                                                                         | `b603567` · v1.4.0                  |
| 8   | 2026-12-12 | 权限架构       | `sys_role` → `is_admin + sys_account_menu`；删除角色页、按钮权限、`v-perms`                                    | 当前工作区                          |
| 9   | 2026-12-12 | Admin UI 升级  | 暖色动态主题、磨砂玻璃、lucide 图标、Inspira Timeline、页签/侧栏重做                                           | `4966895`→`2ad4aff`                 |
| 10  | 2026-12-12 | 方向重置       | 去社区化：共享/关注/公开主页/名片/Webhook 下线；可见性 1=私有 2=公开；H5 放开访客；提醒并入设置                | 当前工作区                          |

## 各阶段说明

### 立项（2026-11-23）

- 目标：把日记、打卡、纪念日、知识库、AI 助手放进一个 monorepo。
- 动作：四端同仓、CI 按路径过滤、语义化发版、Dependabot。
- 结果：v1.0.0，具备可部署骨架。

### 第一次收敛：砍端（2026-11-24）

- 移除了 desktop 桌面端和 bill-mail 邮箱导入，避免维护面过大。
- 全栈 compose 成为唯一部署路径；edge-nginx 版本化进仓。
- 结果：仓库从「多端试验」收敛为 server / web / admin 三端；11-25 agent 加入后成为四端。

### AI 域分割（2026-11-25）

- 把 Java 里的 AI / 知识库模块整体迁到 Python agent（七步）。
- 约束：AI 只写 `ai_*` / `knowledge_*` 表；业务数据走 Java internal 只读接口。
- 结果：v1.1.0，AI 迭代不再牵动 Java 业务库。

### 部署与工程稳定（2026-11-26~27）

- 修复镜像源、Maven settings、agent venv shebang、Redis 环境变量、CI 等部署问题。
- 建立分支验证制：fix/feat 分支 → 服务器验证 → 合 main 发版。
- 补 AI reasoning 持久化、标签 AI 建议、日记详情点赞/互动。
- 结果：v1.1.1~v1.1.6、v1.2.0。

### LangGraph Agent 化（2026-11-27）

- 引入 LangGraph：state / nodes / tools / builder。
- SSE 帧扩展 `tool_call` / `tool_result`；前端工具折叠条、确认卡、Markdown 渲染。
- 写工具采用「agent 解析 → 前端确认 → REST 落库」两段式。
- 结果：v1.3.0。

### 文档与代理体系（2026-11-28）

- 建立 `docs/` 中心：guide / ops / specs / CONVENTIONS / templates。
- 根 `AGENTS.md` + `CLAUDE.md` + 各端 `AGENTS.md`，让新会话能快速接手。
- 结果：跨会话协作有固定入口与写作纪律。

### Admin 双形态（2026-12-10）

- 同一登录入口，按账号权限渲染「管理台」与「C 端」两套壳层。
- 站点配置、菜单搜索、SSE 通知、Markdown 日记、LrTable 表格、卡片式菜单分配。
- 日记/打卡/纪念日改为独立编辑页，管理台与 C 端共用。
- 移除 vue-i18n，品牌文案走静态配置。
- 结果：后台从「管理员专用」变成「管理台 + 个人 C 端」双形态。

### C 端体验重构（2026-12-11）

- 足迹地图重做（地图 + 面板 + 照片查看）。
- 前台外壳、头像下拉弹窗、登录设备 IP/UA 溯源。
- 时间线光束、Inspira Timeline、Markdown 编辑器接入。
- 结果：C 端视觉与交互统一到编辑/档案风格。

### 旧业务下线（2026-12-12）

- 已下线业务模块及其统计、提醒、分析能力整体移除。
- 结果：v1.4.0；仓库只剩日记/打卡/纪念日/知识库/AI 五条主线。

### 权限架构重构（2026-12-12）

- 删除 `sys_role` / `sys_role_menu` / 按钮权限；改为 `sys_account.is_admin` + `sys_account_menu` 逐账号分配。
- 删除角色管理页、`v-perms`、按钮权限码。
- 结果：当前工作区；后台只保留「管理员 / 普通用户」两种口径。

### Admin UI 全局升级（2026-12-12）

- 暖色动态主题、磨砂玻璃、lucide 图标、Inspira Timeline、页签/侧栏/顶栏重做。
- 结果：管理台从「纯表格工作台」升级为纸张/档案桌风格。

### 方向重置：个人生活档案（2026-12-12）

- 产品从「论坛/社区」收敛为单人生活记录工具。
- 下线：共享可见性、关注、公开主页、个人名片/二维码、IM Webhook。
- 可见性编码收敛为 `1=私有 / 2=公开`。
- H5 放开访客：不登录可看公开日记；点赞/评论提示登录。
- 提醒设置并入「设置」；「我的」页通知改右上角、退出登录进 hero 卡。
- 文档按终态重写，删除迁移/重构脚本与历史文档。
- 结果：当前工作区（待提交）。

## 当前状态

| 端            | 状态                                                                    |
| ------------- | ----------------------------------------------------------------------- |
| `apps/server` | 业务接口完整；compile 通过                                              |
| `apps/agent`  | 聊天、生活周报、知识库 RAG                                              |
| `apps/web`    | 日记、打卡、纪念日、那年今日、足迹、AI、公开日记、设置；type-check 通过 |
| `apps/admin`  | 管理台 + C 端双形态；C 端待补标签管理、勋章、打卡记录、那年今日首页块等 |

## 相关文档

- 产品定位与边界：[`docs/specs/product-direction.md`](../specs/product-direction.md)
- 各端待办：[`todos/README.md`](../../todos/README.md)
- 自动发布日志：[`CHANGELOG.md`](../../CHANGELOG.md)
