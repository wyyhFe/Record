---
title: 文章（博客）模块
type: spec
status: Draft
owner: server
created: 2026-12-12
updated: 2026-12-13
summary: 新增文章（Markdown 博客）+ 通用评论/点赞；编辑在 admin、浏览在 H5；评论带来源信息；发布即公开、评论默认开放；日记评论已切通用表；AI 草稿辅助为后续批次。
scope: [apps/server, apps/admin, apps/web]
repos: [Record]
batch: fix/article-module
related: [design.md, ../../ops/article-module.sql, ../../../todos/server/TODO.md]
---

# 文章（博客）模块

> 一句话：做一套 Markdown 文章（博客）功能——admin 后台编辑发布，H5 只读浏览（列表/详情/评论/点赞），并把评论表重构为通用表（带来源信息）。

## 需求

1. **文章 CRUD + Markdown 正文**（`@wyyhfe/lr-markdown-editor`，与日记同一编辑器）、封面图、摘要、分类、标签。
2. **发布运营**：置顶、发布/未发布（默认不发布，无草稿态，**发布即公开、评论默认开放**）、发布时间。
3. **互动**：点赞、评论（楼中楼 + 回复 @某人 + 来源信息 IP/地点/平台/设备）、浏览量（简单 +1）。
4. **编辑在 admin**（管理台），**浏览在 H5**（C 端只读流 + 详情）。
5. **评论表通用化**：新建 `biz_comment` / `biz_like`（`target_type + target_id`），文章接入；**日记评论已切通用表**（design.md §4）。

## 非目标

- 本期**不做**浏览量按账号去重（用户明确：浏览量简单 +1）。
- 本期**不做** AI 草稿辅助（涉及 apps/agent 域，见 `todos/agent/TODO.md`）。
- 文章不做独立媒体表（正文 Markdown 内嵌图片链接，封面走 `cover_path`）。
- 文章不进回收站（admin 直接软删）。

## 设计要点

- **表（全部新增）**：`biz_article`、`biz_article_category`、`biz_tag_rel`（通用标签关系）、`biz_comment`（通用）、`biz_like`（通用）。建表：V1 基线追加 + `docs/ops/article-module.sql`（存量库幂等）。详见 `design.md`。
- **模块**：`modules/article`（照 diary 复制）+ `modules/comment`（通用，`biz_comment`/`biz_like`/`biz_tag_rel` 只归它写）。
- **计数归属守红线**：`biz_article` 只有 article 模块写；评论/点赞/标签增删由 article 服务调通用 Service 后回写计数。
- **接口**：C 端 `/api/articles/**`（H5 只读）；管理端 `/api/admin/articles/**` + `/admin/article-categories/**`。
- **正文格式**：admin 用自有 `@wyyhfe/lr-markdown-editor`（与日记同一编辑器，`panguMarkdown` 落库），正文存 Markdown 源文；H5 用 `marked` + `dompurify` 消毒渲染。
- **标签**：复用现有标签体系，`TagModuleType` 新增 `ARTICLE(2)`。
- **菜单**：admin 页面经 `docs/ops/article-module.sql` 补种 `sys_menu`（启动期无代码种子，菜单初始化走 SQL）。

## 验收标准

- [ ] 后端 `./mvnw verify` 通过（单测无需 DB）。
- [ ] admin `pnpm typecheck`、`pnpm lint:eslint` 通过。
- [ ] web `npm run type-check` 通过。
- [ ] 表结构落 `V1__baseline.sql` + `docs/ops/article-module.sql` 可幂等执行。
- [ ] 文章在 admin 可增删改（Markdown 正文、封面、分类、标签、置顶、发布/未发布）。
- [ ] H5 文章流可浏览（置顶优先、分类筛选），详情 Markdown 渲染、点赞、评论（含楼中楼）可用。
- [ ] 通用评论/点赞表被文章使用；日记评论已切通用表（见 design.md §4）。

## 追溯（提交 / 测试）

- 后端 `article` + `comment` 模块单测
- admin 文章管理页、分类管理页
- H5 文章流 / 详情页
