# Life Record 文档中心

> 本目录只放**项目介绍、方案与契约、教程、运维、参考**类文档；各端待办单独放在仓库根目录 [`todos/`](../todos/README.md)。
> 新文档先看本页决定放哪，再动手写。

## 目录结构

```
docs/
├── README.md            # 本页：统一文档入口
├── CONVENTIONS.md       # 协作与 git 纪律 + 文档写作纪律（模板/front-matter/状态机）
├── _meta/rules.json     # 机器可读文档规则（AI 生成新文档前先读）
├── adr/                 # 架构决策记录（NNNN-kebab-title.md，规划中，有内容再建）
├── architecture/        # 架构与设计（规划中，有内容再建）
├── guide/               # 操作教程（部署/配置 step-by-step）
├── ops/                 # 运维手册（runbook：线上排障、CI/CD）
├── reviews/             # 评审结论快照（规划中，有内容再建）
├── reference/           # 参考手册（项目沿革、术语表等）
├── specs/               # 功能方案与设计（specs/<feature-slug>/{spec,design}.md）
└── templates/           # 文档模板：spec / adr / tasks —— 生成新文档直接套用
```

> 各端待办不在 `docs/` 下：见 [`todos/README.md`](../todos/README.md)（`todos/agent/`、`todos/server/`、`todos/web/`、`todos/admin/`）。
> AI Agent 接入规划与契约（LangGraph → A2A）见 [`todos/agent/agent-integration-plan.md`](../todos/agent/agent-integration-plan.md)。

## 文档索引

### 项目介绍与产品定义

| 文档                                                 | 内容                             |
| ---------------------------------------------------- | -------------------------------- |
| [product-direction.md](./specs/product-direction.md) | 产品定位、功能边界与两端信息架构 |
| [project-history.md](./reference/project-history.md) | 立项至今的重构/方向调整时间线    |

### 规范（CONVENTIONS）

| 文档                               | 内容                                                                            |
| ---------------------------------- | ------------------------------------------------------------------------------- |
| [CONVENTIONS.md](./CONVENTIONS.md) | git 纪律：禁直接改 main、fix 分支验证制、一个批次一个提交、发版规则、生产库红线 |

### 教程（guide）——照着做就能完成

| 文档                                                         | 内容                                                                       |
| ------------------------------------------------------------ | -------------------------------------------------------------------------- |
| [github-oauth-cf-proxy.md](./guide/github-oauth-cf-proxy.md) | 国内服务器 GitHub OAuth 可用化：CF Worker 反代部署全流程（原理/踩坑/回滚） |

### 运维（ops）——线上排障与流程

| 文档                                                       | 内容                                       |
| ---------------------------------------------------------- | ------------------------------------------ |
| [CI-CD.md](./ops/CI-CD.md)                                 | CI/CD 流程说明                             |
| [ssl-nginx-runbook.md](./ops/ssl-nginx-runbook.md)         | 证书续期与 edge-nginx 运维手册             |
| [github-oauth-cf-proxy.md](./ops/github-oauth-cf-proxy.md) | GitHub OAuth 回调修复与 CF Worker 反代部署 |
| [article-module.sql](./ops/article-module.sql)             | 文章模块存量库幂等建表/迁移 SQL            |

### 参考（reference）

| 文档                                                 | 内容                          |
| ---------------------------------------------------- | ----------------------------- |
| [project-history.md](./reference/project-history.md) | 立项至今的重构/方向调整时间线 |

### 功能方案（specs）

| 文档                                                         | 内容                                                                   |
| ------------------------------------------------------------ | ---------------------------------------------------------------------- |
| [article-module/spec.md](./specs/article-module/spec.md)     | 文章（博客）模块：Markdown 文章 + 通用评论/点赞，admin 编辑、H5 浏览   |
| [article-module/design.md](./specs/article-module/design.md) | 文章/评论/点赞表结构设计与建表迁移策略                                 |
| [ai-enhancement/spec.md](./specs/ai-enhancement/spec.md)     | AI 能力完善：agent 链路梳理 + token 计量 / 模型与推理切换 / RAG 进聊天 |

## 写新文档的规则

1. **模板先行**：spec/adr 类文档直接套 [`templates/`](./templates/) 模板（front-matter + 固定小节），不要从零编结构；机器可读规则见 [`_meta/rules.json`](./_meta/rules.json)
2. **先归位**：教程进 `guide/`、排障进 `ops/`、方案/契约进 `specs/`、参考手册进 `reference/`、决策进 `adr/`、评审进 `reviews/`、架构进 `architecture/`；**待办进仓库根 `todos/<端>/TODO.md`**
3. **入口登记**：新文档在上面的索引表加一行
4. **front-matter**：正式文档头部带 `title/type/status/owner/summary/scope/related`，status 按生命周期流转（见 CONVENTIONS.md 文档写作纪律节）
5. **不写日期叙事**：正文不写一次性事件的时间线记录（front-matter 元数据日期除外），保持通用模板风格；`reference/project-history.md` 这类沿革/变更记录除外
6. **UTF-8 无乱码**：文件一律 UTF-8，中文路径避免
