---
title: 文章（博客）模块 · 任务与 TODO
type: tasks
status: Draft
owner: server
created: 2026-12-12
updated: 2026-12-12
summary: 分批次落地文章模块；延期项（AI 润写、浏览量去重、日记评论迁移）集中登记。
scope: [apps/server, apps/admin, apps/web]
repos: [Record]
batch: fix/article-module
related: [spec.md, design.md, ../ops/article-module.sql]
---

# 文章（博客）模块 · 任务与 TODO

## 批次划分

| 批次 | 内容                                                                             | 端     | 验证                                |
| ---- | -------------------------------------------------------------------------------- | ------ | ----------------------------------- |
| B1   | 建表（V1 + `docs/ops/article-module.sql`）+ 后端 `article`/`comment` 模块 + 单测 | server | `./mvnw verify`                     |
| B2   | 文章管理列表 + wangEditor 编辑页 + 分类管理 + 评论管理                           | admin  | `pnpm typecheck` `pnpm lint:eslint` |
| B3   | 文章流（置顶/分类/热门筛选）+ 详情（富文本/点赞/评论）                           | web    | `npm run type-check`                |

## B1 后端清单

- [ ] `TagModuleType` 新增 `ARTICLE(2)`。
- [ ] `modules/comment/`：`Comment`/`Like` 实体 + mapper + `CommentService`/`LikeService` + 通用 VO/DTO。
- [ ] `modules/article/`：`Article`/`ArticleCategory`/`ArticleTagRel` 实体 + mapper + `ArticleService`(impl) + `ArticleController`(C 端) + `AdminArticleController`(/admin) + VO/DTO。
- [ ] C 端 `/articles`：列表(置顶优先/分类/热门/关键词)、详情(+1 浏览)、点赞、评论。
- [ ] 管理端 `/admin/articles` + `/admin/article-categories`：增删改查、发布/未发布、置顶、关闭评论、评论管理。
- [ ] 计数回写：评论/点赞后回写 `comment_count`/`like_count`/`hot_score`/`article_count`。
- [ ] 单测：comment 楼中楼、article 权限与可见性、计数回写。

## B2 admin 清单

- [ ] `views/business/article/index.vue`：LrTable 列表（标题/分类/发布/置顶/浏览量/点赞/评论 + 操作）。
- [ ] `views/business/article/editor.vue`：wangEditor 富文本 + 标题/摘要/封面/分类/标签/可见/置顶/关闭评论/发布。
- [ ] `views/business/article-category/index.vue`：分类树 + 排序 + 启停。
- [ ] `views/business/comment/index.vue`：评论管理（隐藏/删除）。
- [ ] `api/article.ts`（请求走 `src/utils/http`）。
- [ ] 菜单补种（见 `docs/ops/article-module.sql`）。

## B3 web（H5）清单

- [ ] `api/article.ts` + `types/domain.ts` 类型。
- [ ] `views/article/index.vue`：文章流（分类 tab、置顶、热门排序、下拉加载）。
- [ ] `views/article/detail.vue`：富文本渲染（dompurify）+ 点赞 + 评论（楼中楼）+ 分享。
- [ ] 路由 `/articles`、`/articles/:id`（public）。

## 延期 TODO（本期不做，集中登记）

- [ ] **AI 润写/草稿**：接 apps/agent 域（新场景），admin 编辑页内嵌 AI 面板；`biz_article.is_ai_generated` 已预留。
- [ ] **浏览量按账号去重**：用户明确本期不动（简单 +1）；如需去重再建 `biz_article_view(article_id, account_id)` UK。
- [ ] **日记评论迁移**：把 `DiaryServiceImpl` 的评论/点赞切到 `CommentService`/`LikeService`（`target_type=DIARY`），废弃 `biz_diary_comment`/`biz_diary_like`（不 DROP，停用）。
- [ ] **评论点赞**：`biz_comment.like_count` 已预留，后续加 `biz_comment_like` 实现。
- [ ] **文章回收站**：admin 软删复用回收站（当前直接软删）。
- [ ] **作者信息快照**：文章发布时快照 `author_nickname/avatar`（防账号删除后显示残缺）；当前按 User 实时 join。
