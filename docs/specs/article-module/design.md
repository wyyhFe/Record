---
title: 文章（博客）模块 · 设计
type: spec
status: Draft
owner: server
created: 2026-12-12
updated: 2026-12-13
summary: 文章/评论/点赞表结构设计与建表迁移策略（精简版：评论带来源信息；文章只留真实来源数据 + 三个直接展示的计数，发布即公开、评论默认开放、扁平分类）。
scope: [apps/server, apps/admin, apps/web]
repos: [Record]
batch: fix/article-module
related: [spec.md, tasks.md, ../ops/article-module.sql]
---

# 文章（博客）模块 · 设计

## 1. 关键口径（对齐当前代码，勿用旧值）

| 项            | 取值                                             | 说明                                                                                                   |
| ------------- | ------------------------------------------------ | ------------------------------------------------------------------------------------------------------ |
| 发布状态      | `published` `0=未发布(默认)` `1=已发布`          | **唯一生命周期**：无草稿态、无 SHARED、无单独可见范围；默认不发布，发布即公开，发布时写 `published_at` |
| 评论开放      | 已发布即默认允许评论（无独立开关）               | `allow_comment` 已取消，精简字段                                                                       |
| 发布平台      | `platform` `1=WEB H5` `2=ADMIN 后台` `3=ANDROID` | 复用 `DevicePlatform`                                                                                  |
| 评论/点赞来源 | `ip` / `location_name` / `platform` / `device`   | 记录「谁在哪里、什么设备、几点」发的                                                                   |
| 目标类型      | `target_type` `1=DIARY` `2=ARTICLE`              | 通用评论/点赞表的外键语义                                                                              |

## 2. 表结构（全部新增；V1 基线 + 存量库幂等 SQL）

> 建表方式：① 追加 `V1__baseline.sql`（新库全量基线，已不含旧日记互动表）；② 提供 `docs/ops/article-module.sql`
> （存量库幂等建表 + 旧表字段对齐 + 旧数据迁入通用表 + 计数字段校准，末段再 DROP 旧表），生产手工执行。
> **不新增 Flyway V2+；旧表 DROP 前务必备份。**
>
> 表清单：`biz_article`、`biz_article_category`、`biz_tag_rel`（通用标签关系）、`biz_comment`（通用）、`biz_like`（通用）。

### 2.1 `biz_article` 文章主表

> 精简口径（用户拍板去过度设计）：`visibility`/`allow_comment`/`pinned_at`/`source_type`/`is_ai_generated`/
> `word_count`/`read_duration`/`share_count`/`hot_score` 全部取消。只留真实来源数据与三个直接展示的计数
> （浏览/点赞/评论）。发布即公开、评论默认开放。

```sql
CREATE TABLE `biz_article` (
  `id` BIGINT NOT NULL COMMENT '文章 ID',
  `account_id` BIGINT NOT NULL COMMENT '作者账号 ID（后台发布账号）',
  `category_id` BIGINT DEFAULT NULL COMMENT '分类 ID（biz_article_category.id）',
  `title` VARCHAR(255) NOT NULL COMMENT '标题',
  `summary` VARCHAR(512) DEFAULT NULL COMMENT '摘要（列表/SEO description）',
  `content` LONGTEXT NOT NULL COMMENT '正文（Markdown 源文，前端 markdown 渲染）',
  `cover_path` VARCHAR(512) DEFAULT NULL COMMENT '封面图路径',
  `published` TINYINT NOT NULL DEFAULT 0 COMMENT '发布状态：0=未发布 1=已发布（发布即公开）',
  `published_at` DATETIME DEFAULT NULL COMMENT '发布时间',
  `pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶：1=是 0=否',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量（简单 +1，不做去重）',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` INT NOT NULL DEFAULT 0 COMMENT '评论数',
  `deleted_at` DATETIME DEFAULT NULL COMMENT '软删除时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID',
  PRIMARY KEY (`id`),
  KEY `idx_article_publish` (`published`, `published_at`),
  KEY `idx_article_category` (`category_id`),
  KEY `idx_article_pinned` (`pinned`, `published_at`),
  KEY `idx_article_author` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章表';
```

### 2.2 `biz_article_category` 文章分类（扁平）

> 分类只留展示与排序所需：`name`/`sort_order`/`status`。树形、slug、图标/封面、冗余计数全部取消。

```sql
CREATE TABLE `biz_article_category` (
  `id` BIGINT NOT NULL COMMENT '分类 ID',
  `name` VARCHAR(64) NOT NULL COMMENT '分类名',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值（小在前）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=启用 0=停用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `created_by` BIGINT NOT NULL DEFAULT 0,
  `updated_by` BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_article_category_sort` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章分类表';
```

### 2.3 `biz_tag_rel` 通用标签关联（标签关系抽出）

> 标签定义 `biz_user_tag` / `biz_tag_template` **本来就是通用的**（带 `module_type`），不用改；
> 要抽的是关系表：`biz_diary_tag_rel` → 通用 `biz_tag_rel`。文章直接用通用表，**不再建** `biz_article_tag_rel`。

```sql
CREATE TABLE `biz_tag_rel` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签 ID（biz_user_tag.id）',
  `account_id` BIGINT NOT NULL COMMENT '标签归属账号 ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tag_rel` (`target_type`, `target_id`, `tag_id`),
  KEY `idx_tag_rel_tag` (`tag_id`),
  KEY `idx_tag_rel_account` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通用标签关联表（日记/文章共用）';
```

### 2.4 `biz_comment` 通用评论表（日记/文章共用，富化）

```sql
CREATE TABLE `biz_comment` (
  `id` BIGINT NOT NULL COMMENT '评论 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `account_id` BIGINT NOT NULL COMMENT '评论账号 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '直接父评论 ID，顶级为空',
  `root_id` BIGINT DEFAULT NULL COMMENT '楼层根评论 ID，顶级为空',
  `reply_account_id` BIGINT DEFAULT NULL COMMENT '被回复账号 ID（展示 @某人）',
  `content` TEXT NOT NULL COMMENT '评论内容',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '评论点赞数（预留，后续做评论点赞）',
  `ip` VARCHAR(64) DEFAULT NULL COMMENT '发布 IP',
  `location_name` VARCHAR(128) DEFAULT NULL COMMENT '发布地点（逆地理地名）',
  `platform` TINYINT DEFAULT NULL COMMENT '发布平台：1=WEB 2=ADMIN 3=ANDROID',
  `device` VARCHAR(128) DEFAULT NULL COMMENT '发布设备/UA 摘要',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=正常 0=隐藏（审核/折叠）',
  `deleted_at` DATETIME DEFAULT NULL COMMENT '软删除时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评论时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `created_by` BIGINT NOT NULL DEFAULT 0,
  `updated_by` BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_comment_target` (`target_type`, `target_id`, `created_at`),
  KEY `idx_comment_root` (`root_id`),
  KEY `idx_comment_account` (`account_id`),
  KEY `idx_comment_status` (`target_type`, `target_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通用评论表（日记/文章共用）';
```

### 2.5 `biz_like` 通用点赞表（富化）

```sql
CREATE TABLE `biz_like` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `account_id` BIGINT NOT NULL COMMENT '点赞账号 ID',
  `ip` VARCHAR(64) DEFAULT NULL COMMENT '点赞 IP',
  `platform` TINYINT DEFAULT NULL COMMENT '点赞平台：1=WEB 2=ADMIN 3=ANDROID',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_like_target_account` (`target_type`, `target_id`, `account_id`),
  KEY `idx_like_account` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='通用点赞表（日记/文章共用）';
```

## 3. 设计说明（回应「扩展思维」）

- **通用互动/关联层抽出**：`biz_comment` / `biz_like` / `biz_tag_rel` 三张通用表（`target_type+target_id`），
  日记/文章共用；后端已切通用表，存量库旧互动表经 `docs/ops/article-module.sql` 迁入通用表后 DROP。
- **评论来源信息**：`ip`/`location_name`/`platform`/`device` + `created_at` 齐了，满足「谁在哪、什么平台、几点发的」。
- **楼中楼三级**：`parent_id`（直接回复）+ `root_id`（楼层根）+ `reply_account_id`（@某人）。
- **发布/运营（精简后）**：`published/published_at`（发布即公开，无单独可见范围）、`pinned`（置顶优先排序）。
- **内容字段**：`content`(Markdown 源文) + `summary`(列表/SEO，留空由正文纯文本前 160 字兜底) + `cover_path`。
  字数/阅读时长/热度分不入库（纯派生值，前端或 AI 分析再算）。
- **分类（扁平）**：`name`/`sort_order`/`status`；`category_id` 在文章表，删除前按已发布文章数防误删。
- **审核/折叠**：评论 `status`(正常/隐藏) + `like_count` 预留评论点赞。
- **搜索**：关键词命中 `title` / `summary` / `content`（LIKE）。
- **我的互动**：通用表按 `account_id` 反查「我赞过/我评论过」。
- **计数归属**：`biz_article` 只有 article 模块写；评论/点赞/标签增删由 article 服务调通用 Service 后回写计数。
- **标签**：复用现有标签体系，`TagModuleType` 新增 `ARTICLE(2)`。

## 3.1 预留扩展（本期不建表，仅在文档登记）

| 扩展         | 形态                                                    | 说明               |
| ------------ | ------------------------------------------------------- | ------------------ |
| 文章目录 TOC | 前端从 `content` Markdown 提取标题                      | 无需表             |
| 评论点赞     | `biz_comment.like_count` 已留 + 后续 `biz_comment_like` | 本期只留计数列     |
| 收藏         | 通用 `biz_favorite(target_type,target_id,account_id)`   | 未提需求，按需再建 |
| 阅读进度     | 前端 localStorage                                       | 无需表             |
| 作者快照     | 发布时快照 `author_nickname/avatar`                     | 防账号删除后残缺   |

## 4. 存量库迁移（生产执行 `docs/ops/article-module.sql`，幂等可重跑）

按顺序执行（①-④ 可重复；⑤ 为终态，需先确认）：

1. 建 5 张新表（`CREATE TABLE IF NOT EXISTS`）：`biz_article`、`biz_article_category`、`biz_tag_rel`、`biz_comment`、`biz_like`。
2. 旧表字段对齐：`biz_user_tag` / `biz_tag_template` 的 `module_type` 注释更新为 `1=DIARY 2=ARTICLE`（仅文档口径，无破坏性）。
3. 旧数据迁入通用表（`INSERT IGNORE`，幂等）：
   - `biz_diary_comment` → `biz_comment`（`target_type=1`，回填 `root_id` / `reply_account_id` 楼中楼字段）；
   - `biz_diary_like` → `biz_like`（`target_type=1`）；
   - `biz_diary_tag_rel` → `biz_tag_rel`（`target_type=1`，`account_id`=日记作者）。
4. 计数字段校准：`biz_diary.like_count` / `comment_count` 与通用表实际行数对齐。
5. 删除旧表（末段，先跑自检 SELECT 确认迁移无遗漏，再备份后执行 `DROP TABLE`）。

> ⚠️ 旧表 DROP 前务必备份 recordlife 库；自检查询应全部返回 0。新库由 `V1__baseline.sql` 全量覆盖（已不含旧互动表）。
