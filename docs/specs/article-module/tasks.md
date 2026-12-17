---
title: 文章（博客）模块 · 任务与 TODO
type: tasks
status: Draft
owner: server
created: 2026-12-12
updated: 2026-12-13
summary: 分批次落地文章模块；延期项（AI 草稿辅助、浏览量去重、评论点赞等）集中登记；日记互动迁移已完成。
scope: [apps/server, apps/admin, apps/web]
repos: [Record]
batch: fix/article-module
related: [spec.md, design.md, ../ops/article-module.sql]
---

# 文章（博客）模块 · 任务与 TODO

## 批次划分

| 批次  | 内容                                                                                                            | 端     | 验证                                |
| ----- | --------------------------------------------------------------------------------------------------------------- | ------ | ----------------------------------- |
| B1 ✅ | 建表（V1 + `docs/ops/article-module.sql`，含旧表迁移）+ 后端 `article`/`comment` 模块 + 单测 + 日记互动切通用表 | server | `./mvnw verify`                     |
| B2    | 文章管理列表 + Markdown 编辑页（lr-markdown-editor）+ 分类管理                                                  | admin  | `pnpm typecheck` `pnpm lint:eslint` |
| B3    | 文章流（置顶/分类筛选）+ 详情（Markdown/点赞/评论）                                                             | web    | `npm run type-check`                |

## B1 后端清单（✅ 已完成）

- [x] `TagModuleType` 新增 `ARTICLE(2)`。
- [x] `modules/comment/`：`Comment`/`Like`/`TagRel` 实体 + mapper + `CommentService`/`LikeService`/`TagRelService` + 通用 VO/DTO。
- [x] `modules/article/`：`Article`/`ArticleCategory` 实体 + mapper + `ArticleService`(impl) + `ArticleController`(C 端) + `AdminArticleController`(/admin) + VO/DTO。
- [x] C 端 `/articles`：列表(置顶优先/分类/关键词)、详情(+1 浏览)、点赞、评论。
- [x] 管理端 `/admin/articles` + `/admin/article-categories`：增删改查、发布/未发布、置顶。
- [x] 计数回写：评论/点赞后回写 `comment_count`/`like_count`。
- [x] 日记互动切通用表：`DiaryServiceImpl` 的评论/点赞/标签改走 `CommentService`/`LikeService`/`TagRelService`（`target_type=DIARY`），旧实体/mapper 已删。
- [x] 单测：comment 楼中楼、MarkdownTextUtil、tag_rel 通用去重。

## B2 admin 清单

- [x] `views/business/article/index.vue`：LrTable 列表（标题/分类/发布/置顶/浏览量/点赞/评论 + 操作）。
- [x] `views/article-editor/index.vue`：MarkdownEditor（`@wyyhfe/lr-markdown-editor`，与日记同一编辑器）+ 标题/摘要/封面/分类/标签/置顶/发布。
- [x] `views/business/article-category/index.vue`：扁平分类（名称 + 排序 + 启停）。
- [x] `api/article.ts`（请求走 `src/utils/http`）。
- [x] 菜单补种（见 `docs/ops/article-module.sql`）。

> 本期未建评论管理页（菜单已撤）：评论数据在各内容详情维护；如需统一管理台再立 `views/business/comment/index.vue`。

## B3 web（H5）清单

- [x] `api/article.ts` + `types/domain.ts` 类型。
- [x] `views/article/index.vue`：文章流（分类 tab、置顶、下拉加载）。
- [x] `views/article/detail.vue`：Markdown 渲染（marked + dompurify）+ 点赞 + 评论（楼中楼）。
- [x] 路由 `/articles`、`/articles/:id`（public）。

## 延期 TODO（本期不做，集中登记）

- [ ] **AI 草稿辅助**：接 apps/agent 域（新场景），admin 编辑页内嵌 AI 面板；正文分析（字数/阅读时长）由 AI 或前端算，不入库。
- [ ] **浏览量按账号去重**：用户明确本期不动（简单 +1）；如需去重再建 `biz_article_view(article_id, account_id)` UK。
- [x] **日记评论/点赞/标签迁移**（本期已完成）：`DiaryServiceImpl` 已切到 `CommentService`/`LikeService`/`TagRelService`（`target_type=DIARY`）；`biz_diary_comment`/`biz_diary_like`/`biz_diary_tag_rel` 的实体/mapper 已删；存量库经 `docs/ops/article-module.sql` 迁数据后 `DROP`。
- [ ] **评论点赞**：`biz_comment.like_count` 已预留，后续加 `biz_comment_like` 实现。
- [x] **无分类文章列表 NPE**（已修）：`categoryId` 为空时 `loadCategories` 返回 `Map.of()`（JDK 不可变 Map），调用方 `categoryMap.get(null)` 抛 NPE；空分支改用 `Collections.emptyMap()`（允许 null key 查询）。`CommentServiceImpl.loadUsers()` 有同样的 `Map.of()` 模式，但评论 `account_id` 非空，当前不触发，后续统一排查。
- [ ] **文章回收站**：admin 软删复用回收站（当前直接软删）。
- [ ] **作者信息快照**：文章发布时快照 `author_nickname/avatar`（防账号删除后显示残缺）；当前按 User 实时 join。
