# Server 端待办（apps/server）

> 背景与设计：
>
> - 文章模块方案：[docs/specs/article-module/spec.md](../../docs/specs/article-module/spec.md)
> - 文章模块设计：[docs/specs/article-module/design.md](../../docs/specs/article-module/design.md)

## 待办

### 文章模块（延期项）

- [ ] **浏览量按账号去重**：当前简单 +1；如需去重再建 `biz_article_view(article_id, account_id)` UK（关联 web TODO）
- [ ] **评论点赞**：`biz_comment.like_count` 已预留，后续加 `biz_comment_like` 表与点赞/取消接口（关联 web TODO）
- [ ] **收藏**：文章收藏表/接口（关联 web TODO）
- [ ] **文章回收站**：admin 软删复用回收站（当前直接软删；关联 admin TODO）
- [ ] **作者信息快照**：文章发布时快照 `author_nickname/avatar`（防账号删除后显示残缺）；当前按 User 实时 join

### 跨端条目对应的服务端接口

- [ ] **管理台勋章规则 / 评论审核**：如需新增 `/admin/**` 接口，单独立项（与 admin TODO 对应）
- [ ] **AI 用量统计 / 成本估算**：为 admin 用量统计页提供按用户/场景/模型的聚合数据（与 admin TODO 对应）

## 已完成（归档参考）

- 文章模块 B1：表结构（V1 基线 + `docs/ops/article-module.sql`）、`modules/article` + `modules/comment`、C 端 `/articles`、管理端 `/admin/articles` + `/admin/article-categories`、日记评论/点赞/标签切通用表
