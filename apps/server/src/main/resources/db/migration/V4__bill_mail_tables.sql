-- =====================================================================
-- V4: 账单邮箱（小米钱包账单邮件自动导入）
-- 流程：IMAP 轮询 QQ 邮箱（robot@xiaomi.com 来信，zip 附件）
--       → 落 biz_bill_mail_record（待填解压码）
--       → 用户填解压码后解 zip 解析 xlsx → 写入 biz_ledger_entry
-- 授权码 AES-256-GCM 密文入库（主密钥走环境变量 APP_AI_PROVIDER_KEK，
-- 复用 ProviderKeyCipher）。
-- =====================================================================

CREATE TABLE `biz_bill_mail_config` (
    `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`          BIGINT        NOT NULL COMMENT '所属用户（sys_account.id），一人一邮箱',
    `email`            VARCHAR(128)  NOT NULL COMMENT '监听的邮箱地址（QQ 邮箱）',
    `auth_code_cipher` VARCHAR(2048) NOT NULL COMMENT 'IMAP 授权码 AES-256-GCM 密文',
    `enabled`          TINYINT       NOT NULL DEFAULT 1 COMMENT '监听开关：1 启用 / 0 停用',
    `last_check_at`    DATETIME      NULL COMMENT '上次轮询时间',
    `last_error`       VARCHAR(500)  NULL COMMENT '上次轮询错误摘要',
    `created_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `created_by`       BIGINT        NOT NULL DEFAULT 0 COMMENT '创建用户 ID',
    `updated_by`       BIGINT        NOT NULL DEFAULT 0 COMMENT '更新用户 ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_bill_mail_config_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT '账单邮箱监听配置';

CREATE TABLE `biz_bill_mail_record` (
    `id`              BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`         BIGINT        NOT NULL COMMENT '所属用户（sys_account.id）',
    `message_id`      VARCHAR(255)  NOT NULL COMMENT '邮件 Message-ID（去重键）',
    `subject`         VARCHAR(255)  NULL COMMENT '邮件主题',
    `from_addr`       VARCHAR(128)  NULL COMMENT '发件人地址',
    `attachment_name` VARCHAR(255)  NULL COMMENT 'zip 附件原始文件名，如 2026.01.01-2026.11.20.zip',
    `period_start`    DATE          NULL COMMENT '账单起始日期（从附件名解析）',
    `period_end`      DATE          NULL COMMENT '账单截止日期（从附件名解析）',
    `zip_path`        VARCHAR(512)  NULL COMMENT 'zip 落盘相对路径（storage-dir 下）',
    `status`          VARCHAR(16)   NOT NULL DEFAULT 'PENDING_CODE' COMMENT '状态：PENDING_CODE 待填解压码 / IMPORTED 已导入 / FAILED 导入失败可重试 / DISMISSED 已忽略',
    `imported_count`  INT           NULL COMMENT '成功导入条数',
    `error_message`   VARCHAR(1000) NULL COMMENT '最近一次导入失败原因',
    `received_at`     DATETIME      NOT NULL COMMENT '邮件接收时间',
    `created_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `created_by`      BIGINT        NOT NULL DEFAULT 0 COMMENT '创建用户 ID，系统任务写 0',
    `updated_by`      BIGINT        NOT NULL DEFAULT 0 COMMENT '更新用户 ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_bill_mail_record_msg` (`user_id`, `message_id`),
    KEY `idx_bill_mail_record_user_status` (`user_id`, `status`, `received_at`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT '账单邮件导入记录';
