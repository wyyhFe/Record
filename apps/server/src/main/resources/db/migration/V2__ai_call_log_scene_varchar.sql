-- =====================================================================
-- V2: ai_call_log.scene 由 TINYINT 编码改为 VARCHAR 语义字符串
-- 原因：实体 AiCallLog.scene 为 String，AiServiceImpl 写入 'CHAT_STREAM' /
--       'BILL_ANALYSIS' 等字符串，与 V1 的 TINYINT 定义不一致，导致
--       ai_call_log 写入静默失败（try-catch 吞异常）。
-- 对齐 schema.sql 的 VARCHAR(32) 定义，并把历史数字编码回填为语义值。
-- =====================================================================

ALTER TABLE `biz_ai_call_log`
    MODIFY COLUMN `scene` VARCHAR(32) NOT NULL COMMENT '调用场景：CHAT / CHAT_STREAM / BILL_ANALYSIS';

UPDATE `biz_ai_call_log`
SET `scene` = CASE `scene`
    WHEN '1' THEN 'CHAT'
    WHEN '2' THEN 'CHAT_STREAM'
    WHEN '3' THEN 'BILL_ANALYSIS'
    ELSE `scene`
  END
WHERE `scene` IN ('1', '2', '3');
