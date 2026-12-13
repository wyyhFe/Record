# 待办 TODO

> 产品定位与边界见 [`docs/specs/product-direction.md`](./specs/product-direction.md)。
> 项目沿革与重构记录见 [`docs/reference/project-history.md`](./reference/project-history.md)。
> 本文件只记录当前还没做的功能，不保留历史重构记录。

## 当前状态

| 端                            | 状态                                                                                   |
| ----------------------------- | -------------------------------------------------------------------------------------- |
| `apps/web`（H5）              | 日记、打卡、纪念日、那年今日、足迹、AI、公开日记、我的；type-check 通过                |
| `apps/admin`（管理台 + C 端） | 管理台完整；C 端已有今天/日记/打卡/纪念日/知识库/足迹/AI，缺少下列页面；typecheck 通过 |
| `apps/server`                 | 业务接口完整；compile 通过                                                             |
| `apps/agent`                  | AI 对话、生活周报、知识库 RAG                                                          |

## P0 · 文章（博客）模块

> 完整设计/表结构/批次见 [`docs/specs/article-module/`](./specs/article-module/)（spec + design + tasks）；
> 存量库幂等建表脚本 [`docs/ops/article-module.sql`](./ops/article-module.sql)。

- [x] **表结构**（已落 V1 基线 + 幂等 SQL）：`biz_article`、`biz_article_category`、`biz_tag_rel`（通用标签关系）、`biz_comment`（通用，带 IP/地点/平台/设备）、`biz_like`（通用）
- [x] **后端**：`modules/article` + `modules/comment`（通用 Service）；`TagModuleType` 加 `ARTICLE(2)`；C 端 `/articles`、管理端 `/admin/articles` + `/admin/article-categories`
- [x] **admin**：文章列表 + Markdown 编辑页 + 分类管理（菜单经 ops SQL 补种）；评论管理页本期未建，评论在各内容详情维护
- [x] **H5**：文章流（置顶/分类）+ 详情（Markdown 渲染/点赞/评论）
- [x] **旧表迁移**：后端已把日记评论/点赞/标签切到通用表；存量库执行 `docs/ops/article-module.sql` ①-④（幂等迁数据 + 计数校准）后，末段 ⑤ `DROP` 旧表 `biz_diary_comment`/`biz_diary_like`/`biz_diary_tag_rel`（先备份、自检无遗漏）
- [ ] **延期**：AI 润写/草稿、浏览量按账号去重（本期 +1）、评论点赞、收藏

## P0 · Admin C 端补齐

- [ ] **标签管理**：当前账号的标签列表、系统模板、新建/删除；位置 `views/user-center/tags`，接口复用 `api/tags.ts`
- [ ] **我的勋章**：勋章墙（全部/已获得/未获得 + 收集进度）；接口补 `/checkin/medals` 封装
- [ ] **打卡记录**：按日期查看当日明细；复用 `getCheckinDayTimeline` 封装
- [ ] **补卡**：本月剩余次数 + 补卡入口；补 `/checkin/records/mend`、`/checkin/mend-remaining`
- [ ] **那年今日**：不建独立页，在 admin C 端首页 `/me/home` 加一块

新增 C 端页面需要同步 `sys_menu` 的 `layout=user` 菜单行：
新库改 `V1__baseline.sql`，存量库另出幂等 SQL。

## P1 · Admin C 端体验对齐

- [ ] **日记互动**：详情页补点赞、评论列表/发表/删除、分享；列表补点赞/评论数
- [ ] **生活周报**：列表、生成、详情；agent 接口已存在
- [ ] **日记列表筛选**：公开/私有可见范围筛选
- [ ] **首页**：天气/每日短句、勋章快捷入口、跨模块最近记录（按需）

## P2 · 可选

- [ ] **AI 会话管理**：新建/切换/重命名/删除抽屉，思考过程，工具调用卡片
- [ ] **管理台勋章规则 / 评论审核**：需要新增 server `/admin/**` 接口，单独立项
- [ ] **标签模板 CRUD**：运营标签库目前只能查看模板并添加到账号

## 验证

```bash
cd apps/web && npm run type-check
cd apps/admin && pnpm typecheck
cd apps/server && ./mvnw -q -o compile -DskipTests
cd apps/agent && uv run ruff check . && uv run mypy app && uv run pytest
```

## 永不触碰

- 生产库严禁 DROP
- `.env`、`application-dev.yaml` 本地凭据、skip-worktree 文件
- 新增 Flyway V2+（V1 是唯一迁移文件）
- CI workflow 文件
