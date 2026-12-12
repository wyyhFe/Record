-- =====================================================================
-- 文章（博客）模块 — 存量库幂等建表 + 菜单/分类补种
--
-- 用途：给已在运行的库补文章模块结构。新库由 V1__baseline.sql 全量基线覆盖。
-- 约定：只 CREATE TABLE IF NOT EXISTS + 幂等 INSERT，绝不 DROP；可重复执行。
-- 执行：先备份，再在 recordlife 库执行本脚本，最后重启后端。
-- 关联文档：docs/specs/article-module/{spec,design,tasks}.md
-- =====================================================================

-- ① 文章主表 ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_article` (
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
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量（简单 +1）',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '点赞数',
  `comment_count` INT NOT NULL DEFAULT 0 COMMENT '评论数',
  `share_count` INT NOT NULL DEFAULT 0 COMMENT '分享次数',
  `hot_score` INT NOT NULL DEFAULT 0 COMMENT '热度分（view*1+like*3+comment*5+share*2）',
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

-- ② 文章分类 ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_article_category` (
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

-- ③ 文章与标签关联 ----------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_article_tag_rel` (
  `id` BIGINT NOT NULL COMMENT '主键 ID',
  `article_id` BIGINT NOT NULL COMMENT '文章 ID',
  `tag_id` BIGINT NOT NULL COMMENT '标签 ID（biz_user_tag.id）',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_tag_rel` (`article_id`, `tag_id`),
  KEY `idx_article_tag_rel_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文章与标签关联表';

-- ④ 通用评论表 --------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_comment` (
  `id` BIGINT NOT NULL COMMENT '评论 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `account_id` BIGINT NOT NULL COMMENT '评论账号 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '直接父评论 ID，顶级为空',
  `root_id` BIGINT DEFAULT NULL COMMENT '楼层根评论 ID，顶级为空',
  `reply_account_id` BIGINT DEFAULT NULL COMMENT '被回复账号 ID（展示 @某人）',
  `content` TEXT NOT NULL COMMENT '评论内容',
  `content_type` TINYINT NOT NULL DEFAULT 1 COMMENT '内容类型：1=TEXT 2=RICH_TEXT',
  `like_count` INT NOT NULL DEFAULT 0 COMMENT '评论点赞数（预留）',
  `ip` VARCHAR(64) DEFAULT NULL COMMENT '发布 IP',
  `location_name` VARCHAR(128) DEFAULT NULL COMMENT '发布地点（逆地理地名）',
  `platform` TINYINT DEFAULT NULL COMMENT '发布平台：1=WEB 2=ADMIN 3=ANDROID',
  `device` VARCHAR(128) DEFAULT NULL COMMENT '发布设备/UA 摘要',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1=正常 0=隐藏',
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

-- ⑤ 通用点赞表 --------------------------------------------------------
CREATE TABLE IF NOT EXISTS `biz_like` (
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

-- ⑥ 菜单补种（幂等：按 name 判空；目录先于页面） ----------------------
INSERT INTO `sys_menu` (`id`, `parent_id`, `name`, `path`, `component`, `redirect`, `meta`, `menu_type`, `status`)
SELECT 33, NULL, 'ArticleDir', '/article', NULL, '/article/list',
       '{"title":"文章管理","icon":"ep:document","rank":13,"showLink":true}', 1, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `name` = 'ArticleDir');

INSERT INTO `sys_menu` (`id`, `parent_id`, `name`, `path`, `component`, `redirect`, `meta`, `menu_type`, `status`)
SELECT 43, 33, 'ArticleList', '/article/list', 'business/article/index', NULL,
       '{"title":"文章列表","rank":1,"showLink":true,"showParent":true}', 2, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `name` = 'ArticleList');

INSERT INTO `sys_menu` (`id`, `parent_id`, `name`, `path`, `component`, `redirect`, `meta`, `menu_type`, `status`)
SELECT 47, 33, 'ArticleCategory', '/article/category', 'business/article-category/index', NULL,
       '{"title":"文章分类","rank":2,"showLink":true,"showParent":true}', 2, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `name` = 'ArticleCategory');

INSERT INTO `sys_menu` (`id`, `parent_id`, `name`, `path`, `component`, `redirect`, `meta`, `menu_type`, `status`)
SELECT 64, 60, 'CommentManage', '/ops/comment', 'business/comment/index', NULL,
       '{"title":"评论管理","rank":4,"showLink":true,"showParent":true}', 2, 1
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `sys_menu` WHERE `name` = 'CommentManage');

-- ⑦ 默认分类补种（幂等） ----------------------------------------------
INSERT INTO `biz_article_category` (`id`, `parent_id`, `name`, `slug`, `description`, `sort_order`, `status`, `created_by`, `updated_by`)
SELECT 1001, NULL, '随笔', 'essay', '生活随想、日常记录', 1, 1, 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_article_category` WHERE `slug` = 'essay');

INSERT INTO `biz_article_category` (`id`, `parent_id`, `name`, `slug`, `description`, `sort_order`, `status`, `created_by`, `updated_by`)
SELECT 1002, NULL, '技术', 'tech', '技术分享与总结', 2, 1, 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_article_category` WHERE `slug` = 'tech');

INSERT INTO `biz_article_category` (`id`, `parent_id`, `name`, `slug`, `description`, `sort_order`, `status`, `created_by`, `updated_by`)
SELECT 1003, NULL, '生活', 'life', '旅行、美食、生活方式', 3, 1, 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_article_category` WHERE `slug` = 'life');
