---
title: 文章（博客）模块 · 设计
type: spec
status: Draft
owner: server
created: 2026-12-12
updated: 2026-12-12
summary: 文章/评论/点赞表结构设计与建表迁移策略（富化版：评论带来源信息、文章带运营与 SEO 字段、发布三态收敛为 发布/未发布）。
scope: [apps/server, apps/admin, apps/web]
repos: [Record]
batch: fix/article-module
related: [spec.md, tasks.md, ../ops/article-module.sql]
---

# 文章（博客）模块 · 设计

## 1. 关键口径（对齐当前代码，勿用旧值）

| 项                    | 取值                                             | 说明                                              |
| --------------------- | ------------------------------------------------ | ------------------------------------------------- |
| 可见范围 `visibility` | `1=PRIVATE 仅自己` `2=PUBLIC 公开`               | 沿用 `VisibilityType`，**已无 SHARED=3**          |
| 发布状态              | `published` `0=未发布(默认)` `1=已发布`          | **无草稿态**，默认不发布；发布时写 `published_at` |
| 发布平台              | `platform` `1=WEB H5` `2=ADMIN 后台` `3=ANDROID` | 复用 `DevicePlatform`                             |
| 评论/点赞来源         | `ip` / `location_name` / `platform` / `device`   | 记录「谁在哪里、什么设备、几点」发的              |
| 目标类型              | `target_type` `1=DIARY` `2=ARTICLE`              | 通用评论/点赞表的外键语义                         |

## 2. 表结构（全部新增；V1 基线 + 存量库幂等 SQL）

> 建表方式：① 追加 `V1__baseline.sql`（新库全量基线）；② 提供 `docs/ops/article-module.sql`（存量库幂等
> `CREATE TABLE IF NOT EXISTS` + 菜单/分类补种），生产手工执行。**不新增 Flyway V2+，生产库不 DROP。**

### 2.1 `biz_article` 文章主表

```sql
CREATE TABLE `biz_article` (
  `id` BIGINT NOT NULL COMMENT '文章 ID',
  `account_id` BIGINT NOT NULL COMMENT '作者账号 ID（后台发布账号）',
  `category_id` BIGINT DEFAULT NULL COMMENT '分类 ID（biz_article_category.id）',
  `title` VARCHAR(255) NOT NULL COMMENT '标题',
  `summary` VARCHAR(512) DEFAULT NULL COMMENT '摘要（列表/SEO description）',
  `content` LONGTEXT NOT NULL COMMENT '正文（富文本 HTML）',
  `content_text` MEDIUMTEXT DEFAULT NULL COMMENT '正文纯文本（搜索/字数/摘要兜底）',
  `cover_path` VARCHAR(512) DEFAULT NULL COMMENT '封面图路径',
  `visibility` TINYINT NOT NULL DEFAULT 2 COMMENT '可见范围：1=PRIVATE 2=PUBLIC',
  `published` TINYINT NOT NULL DEFAULT 0 COMMENT '发布状态：0=未发布 1=已发布',
  `published_at` DATETIME DEFAULT NULL COMMENT '发布时间',
  `allow_comment` TINYINT NOT NULL DEFAULT 1 COMMENT '是否允许评论：1=是 0=否',
  `pinned` TINYINT NOT NULL DEFAULT 0 COMMENT '是否置顶：1=是 0=否',
  `pinned_at` DATETIME DEFAULT NULL COMMENT '置顶时间',
  `source_type` TINYINT NOT NULL DEFAULT 1 COMMENT '来源：1=原创 2=转载',
  `is_ai_generated` TINYINT NOT NULL DEFAULT 0 COMMENT '是否 AI 辅助生成：1=是 0=否',
  `word_count` INT NOT NULL DEFAULT 0 COMMENT '正文字数',
  `read_duration` INT NOT NULL DEFAULT 0 COMMENT '预计阅读时长（分钟）',
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量（简单 +1，不做去重）',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` INT NOT NULL DEFAULT 0 COMMENT '评论数',
  `share_count` INT NOT NULL DEFAULT 0 COMMENT '分享次数',
  `hot_score` INT NOT NULL DEFAULT 0 COMMENT '热度分（view*1+like*3+comment*5+share*2，定时/发布时重算）',
  `deleted_at` DATETIME DEFAULT NULL COMMENT '软删除时间',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `created_by` BIGINT NOT NULL DEFAULT 0 COMMENT '创建人账号 ID',
  `updated_by` BIGINT NOT NULL DEFAULT 0 COMMENT '更新人账号 ID',
  PRIMARY KEY (`id`),
  KEY `idx_article_publish` (`published`, `published_at`),
  KEY `idx_article_category` (`category_id`),
  KEY `idx_article_pinned` (`pinned`, `published_at`),
  KEY `idx_article_author` (`account_id`),
  KEY `idx_article_hot` (`published`, `hot_score`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章表';
```

### 2.2 `biz_article_category` 文章分类（树形）

```sql
CREATE TABLE `biz_article_category` (
  `id` BIGINT NOT NULL COMMENT '分类 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '父分类 ID，顶级为空',
  `name` VARCHAR(64) NOT NULL COMMENT '分类名',
  `slug` VARCHAR(64) DEFAULT NULL COMMENT 'URL 标识（小写字母数字连字符，唯一）',
  `description` VARCHAR(255) DEFAULT NULL COMMENT '描述',
  `icon_path` VARCHAR(512) DEFAULT NULL COMMENT '图标路径',
  `cover_path` VARCHAR(512) DEFAULT NULL COMMENT '分类封面路径',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序值（小在前）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=启用 0=停用',
  `article_count` INT NOT NULL DEFAULT 0 COMMENT '已发布文章数（冗余，增量维护）',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `created_by` BIGINT NOT NULL DEFAULT 0,
  `updated_by` BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_category_slug` (`slug`),
  KEY `idx_article_category_parent` (`parent_id`),
  KEY `idx_article_category_sort` (`status`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章分类表';
```

### 2.3 `biz_article_tag_rel` 文章与标签关联

```sql
CREATE TABLE `biz_article_tag_rel` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `article_id` BIGINT NOT NULL COMMENT '文章 ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签 ID（biz_user_tag.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_tag_rel` (`article_id`, `tag_id`),
  KEY `idx_article_tag_rel_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章与标签关联表';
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
  `content_type` TINYINT NOT NULL DEFAULT 1 COMMENT '内容类型：1=TEXT 2=RICH_TEXT',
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

- **评论来源信息**：`ip`/`location_name`/`platform`/`device` + `created_at` 齐了，满足「谁在哪、什么平台、几点发的」。
- **楼中楼三级**：`parent_id`（直接回复）+ `root_id`（楼层根）+ `reply_account_id`（@某人），原 `biz_diary_comment` 只有 `parent_id`。
- **运营字段**：`pinned/pinned_at`、`hot_score`（热门排序）、`published/published_at`、`share_count`。
- **内容字段**：`content`(HTML) + `content_text`(纯文本，搜索/字数/摘要) + `word_count`/`read_duration` + `cover_path`。
- **审核/折叠**：评论 `status`(正常/隐藏) + `content_type`(TEXT/RICH_TEXT) + `like_count` 预留评论点赞。
- **分类**：树形 + `slug` + `article_count`（增量维护）+ 封面/图标。
- **计数归属**：`biz_article` 只有 article 模块写；评论/点赞增删由 article 服务调 `CommentService`/`LikeService` 后回写 `comment_count`/`like_count`/`hot_score`。
- **标签**：复用现有标签体系，`TagModuleType` 新增 `ARTICLE(2)`。

## 4. 存量库迁移（生产执行 `docs/ops/article-module.sql`，幂等）

1. 建 5 张表（`CREATE TABLE IF NOT EXISTS`）。
2. 补 `sys_menu`（文章管理 / 文章分类 / 评论管理 三个目录+页面；幂等 `INSERT ... ON DUPLICATE KEY` 或按 name 判空）。
3. 预置默认分类（如「随笔」「技术」「生活」），空则不插。
4. 新库由 `V1__baseline.sql` 全量覆盖（含菜单 INSERT）。

> ⚠️ 生产库严禁 DROP；本脚本只 CREATE/INSERT，可重复执行。
