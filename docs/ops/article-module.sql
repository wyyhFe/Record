-- =====================================================================
-- 文章（博客）模块 — 存量库迁移脚本（幂等可重跑）
--
-- 用途：给已在运行的库补文章模块结构，并把旧的日记互动表（评论/点赞/标签）
--       迁到通用表后停用。新库由 V1__baseline.sql 全量基线覆盖（已不含旧互动表）。
-- 约定：①-④ 段只 CREATE/ALTER/INSERT，可重复执行；⑤ 段 DROP 旧表，需先确认。
-- 注意：若此前已按旧版（含 visibility/hot_score/树形分类等）建过 biz_article / biz_article_category，
--       请先 DROP 这两张表再跑本脚本（字段已精简，IF NOT EXISTS 不会改已有表）。
-- 执行顺序：
--   ① 新表建全（幂等）→ ② 旧表字段对齐 → ③ 旧数据迁入通用表 →
--   ④ 计数字段校准 → ⑤ 删除旧表（最后一步，先备份再跑）
-- 关联文档：docs/specs/article-module/{spec,design,tasks}.md
-- =====================================================================

-- ① 新表建全（幂等，与 V1 基线结构一致）-------------------------------

-- ①-1 文章主表
CREATE TABLE IF NOT EXISTS `biz_article` (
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
  `view_count` INT NOT NULL DEFAULT 0 COMMENT '浏览量（简单 +1）',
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

-- ①-2 文章分类（扁平，够用为止）
CREATE TABLE IF NOT EXISTS `biz_article_category` (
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

-- ①-3 通用标签关联表（标签关系抽出；文章/日记共用）
CREATE TABLE IF NOT EXISTS `biz_tag_rel` (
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

-- ①-4 通用评论表
CREATE TABLE IF NOT EXISTS `biz_comment` (
  `id` BIGINT NOT NULL COMMENT '评论 ID',
  `target_type` TINYINT NOT NULL COMMENT '目标类型：1=DIARY 2=ARTICLE',
  `target_id` BIGINT NOT NULL COMMENT '目标 ID',
  `account_id` BIGINT NOT NULL COMMENT '评论账号 ID',
  `parent_id` BIGINT DEFAULT NULL COMMENT '直接父评论 ID，顶级为空',
  `root_id` BIGINT DEFAULT NULL COMMENT '楼层根评论 ID，顶级为空',
  `reply_account_id` BIGINT DEFAULT NULL COMMENT '被回复账号 ID（展示 @某人）',
  `content` TEXT NOT NULL COMMENT '评论内容',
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

-- ①-5 通用点赞表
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

-- ② 旧表字段对齐（幂等；无破坏性变更）-------------------------------
-- 标签定义表 module_type 注释对齐到 1=DIARY 2=ARTICLE（功能无影响，仅文档口径）。
ALTER TABLE `biz_user_tag`
  MODIFY COLUMN `module_type` TINYINT NOT NULL COMMENT '所属模块：1=DIARY 2=ARTICLE';

ALTER TABLE `biz_tag_template`
  MODIFY COLUMN `module_type` TINYINT NOT NULL COMMENT '所属模块：1=DIARY 2=ARTICLE';

-- ③ 旧数据迁入通用表（幂等：新表已有 UK/PK 防重，重复执行不产生脏数据）--
-- ③-1 日记评论 → biz_comment（target_type=1）
INSERT IGNORE INTO `biz_comment`
  (`id`, `target_type`, `target_id`, `account_id`, `parent_id`, `root_id`, `reply_account_id`,
   `content`, `like_count`, `ip`, `location_name`, `platform`, `device`,
   `status`, `deleted_at`, `created_at`, `updated_at`, `created_by`, `updated_by`)
SELECT c.`id`, 1, c.`diary_id`, c.`account_id`, c.`parent_id`, NULL, NULL,
       c.`content`, 0, NULL, NULL, NULL, NULL,
       1, NULL, c.`created_at`, c.`updated_at`, c.`created_by`, c.`updated_by`
FROM `biz_diary_comment` c
WHERE NOT EXISTS (SELECT 1 FROM `biz_comment` b WHERE b.`id` = c.`id` AND b.`target_type` = 1);

-- ③-2 楼中楼 root_id / reply_account_id 回填（旧表只有一层 parent_id）
-- 一级回复（父为顶级评论）：root_id = 父评论 id
UPDATE `biz_comment` c
JOIN `biz_comment` p ON c.`parent_id` = p.`id`
SET c.`root_id` = p.`id`
WHERE c.`target_type` = 1 AND c.`root_id` IS NULL AND p.`target_type` = 1 AND p.`parent_id` IS NULL;

-- 更深回复：root_id = 父评论的 root_id
UPDATE `biz_comment` c
JOIN `biz_comment` p ON c.`parent_id` = p.`id`
SET c.`root_id` = p.`root_id`
WHERE c.`target_type` = 1 AND c.`root_id` IS NULL AND p.`target_type` = 1 AND p.`root_id` IS NOT NULL;

-- 被回复人 = 父评论作者
UPDATE `biz_comment` c
JOIN `biz_comment` p ON c.`parent_id` = p.`id`
SET c.`reply_account_id` = p.`account_id`
WHERE c.`target_type` = 1 AND c.`parent_id` IS NOT NULL AND p.`target_type` = 1;

-- ③-3 日记点赞 → biz_like（target_type=1）
INSERT IGNORE INTO `biz_like`
  (`id`, `target_type`, `target_id`, `account_id`, `ip`, `platform`, `created_at`)
SELECT l.`id`, 1, l.`diary_id`, l.`account_id`, NULL, NULL, CURRENT_TIMESTAMP
FROM `biz_diary_like` l
WHERE NOT EXISTS (SELECT 1 FROM `biz_like` b WHERE b.`id` = l.`id`);

-- ③-4 日记标签 → biz_tag_rel（target_type=1，account_id=日记作者）
INSERT IGNORE INTO `biz_tag_rel`
  (`id`, `target_type`, `target_id`, `tag_id`, `account_id`)
SELECT t.`id`, 1, t.`diary_id`, t.`tag_id`, d.`account_id`
FROM `biz_diary_tag_rel` t
JOIN `biz_diary` d ON d.`id` = t.`diary_id`
WHERE NOT EXISTS (SELECT 1 FROM `biz_tag_rel` b WHERE b.`id` = t.`id`);

-- ④ 计数字段校准（biz_diary.like_count / comment_count 与通用表对齐）--
UPDATE `biz_diary` d
LEFT JOIN (SELECT `target_id`, COUNT(*) AS `cnt` FROM `biz_like` WHERE `target_type` = 1 GROUP BY `target_id`) l
       ON l.`target_id` = d.`id`
LEFT JOIN (SELECT `target_id`, COUNT(*) AS `cnt` FROM `biz_comment` WHERE `target_type` = 1 AND `deleted_at` IS NULL GROUP BY `target_id`) c
       ON c.`target_id` = d.`id`
SET d.`like_count` = COALESCE(l.`cnt`, 0),
    d.`comment_count` = COALESCE(c.`cnt`, 0);

-- ⑤ 删除旧表（最后一步：确认 ③ 已执行且迁移无遗漏后再跑）-------------
-- 迁移完整性自检（应全部返回 0，否则勿执行 DROP）：
--   SELECT
--     (SELECT COUNT(*) FROM `biz_diary_comment` c WHERE NOT EXISTS (SELECT 1 FROM `biz_comment` b WHERE b.`id` = c.`id` AND b.`target_type` = 1)) AS miss_comment,
--     (SELECT COUNT(*) FROM `biz_diary_like`    l WHERE NOT EXISTS (SELECT 1 FROM `biz_like`    b WHERE b.`id` = l.`id`)) AS miss_like,
--     (SELECT COUNT(*) FROM `biz_diary_tag_rel` t WHERE NOT EXISTS (SELECT 1 FROM `biz_tag_rel` b WHERE b.`id` = t.`id`)) AS miss_tag;
-- 生产库严禁随意 DROP：执行前务必备份 recordlife 库。
DROP TABLE IF EXISTS `biz_diary_comment`;
DROP TABLE IF EXISTS `biz_diary_like`;
DROP TABLE IF EXISTS `biz_diary_tag_rel`;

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

-- ⑦ 默认分类补种（幂等；slug 已取消，按 name 判空）
INSERT INTO `biz_article_category` (`id`, `name`, `sort_order`, `status`, `created_by`, `updated_by`)
SELECT 1001, '随笔', 1, 1, 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_article_category` WHERE `name` = '随笔');

INSERT INTO `biz_article_category` (`id`, `name`, `sort_order`, `status`, `created_by`, `updated_by`)
SELECT 1002, '技术', 2, 1, 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_article_category` WHERE `name` = '技术');

INSERT INTO `biz_article_category` (`id`, `name`, `sort_order`, `status`, `created_by`, `updated_by`)
SELECT 1003, '生活', 3, 1, 0, 0
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM `biz_article_category` WHERE `name` = '生活');
