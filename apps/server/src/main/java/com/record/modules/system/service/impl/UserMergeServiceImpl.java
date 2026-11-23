package com.record.modules.system.service.impl;

import com.record.common.constant.RedisKeyConstants;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.modules.system.service.UserMergeService;
import com.record.modules.user.mapper.UserMapper;
import com.record.modules.user.model.entity.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 后台账号合并实现（账号模型 v2）。
 * 用 JdbcTemplate 跑原生 SQL，避免 MyBatis-Plus 单表 update 在跨多张表场景下的样板代码。
 * 注意：业务表已统一 account_id 列名；不含 account_id 的从表（media/rel/chunk 等）随主行级联。
 */
@Service
public class UserMergeServiceImpl implements UserMergeService {

    private static final Logger log = LoggerFactory.getLogger(UserMergeServiceImpl.class);

    /** 业务表里 account_id 唯一的（直接 UPDATE 不会撞唯一索引）。 */
    private static final List<String> SIMPLE_TABLES = List.of(
            "biz_diary",
            "biz_diary_comment",
            "biz_ledger_book",
            "biz_ledger_entry",
            "biz_checkin_task",
            "biz_checkin_record",
            "biz_memorial_day",
            "biz_recycle_bin",
            "biz_ai_bill_analysis_record",
            "biz_ai_call_log",
            "biz_knowledge_base",
            "biz_knowledge_document",
            "biz_checkin_tag",
            "biz_user_medal",
            "biz_notification"
    );

    /**
     * account_id 参与 UNIQUE 索引的；
     * 用 UPDATE IGNORE 把 source 的搬到 target，撞 UK 的留着，再 DELETE 清掉剩余 source。
     * 含义：target 已有相同 key 时优先保留 target 的，丢掉 source 的。
     */
    private static final List<String> UK_CONFLICT_TABLES = List.of(
            "biz_user_tag",          // UK (account_id, module_type, ledger_type, name)
            "biz_diary_like",        // UK (diary_id, account_id)
            "biz_reminder_plan",     // UK (account_id, business_type, target_id)
            "sys_user_role",         // UK (account_id, role_id)
            "sys_identity_binding"   // UK (account_id, provider) + UK (provider, provider_user_id)
    );

    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    public UserMergeServiceImpl(UserMapper userMapper,
                                JdbcTemplate jdbcTemplate,
                                StringRedisTemplate stringRedisTemplate) {
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    @Transactional
    public void merge(Long sourceAccountId, Long targetAccountId) {
        if (sourceAccountId == null || targetAccountId == null) {
            throw new BusinessException(ErrorCode.USER_ERROR, "source/target 账号 ID 必填");
        }
        if (sourceAccountId.equals(targetAccountId)) {
            throw new BusinessException(ErrorCode.USER_ERROR, "源账号和目标账号不能相同");
        }
        User source = userMapper.selectById(sourceAccountId);
        User target = userMapper.selectById(targetAccountId);
        if (source == null) {
            throw new BusinessException(ErrorCode.USER_ERROR, "源账号不存在");
        }
        if (target == null) {
            throw new BusinessException(ErrorCode.USER_ERROR, "目标账号不存在");
        }
        if (source.getMergedIntoAccountId() != null) {
            throw new BusinessException(ErrorCode.USER_ERROR, "源账号已被合并过，无法重复合并");
        }
        if (target.getMergedIntoAccountId() != null) {
            throw new BusinessException(ErrorCode.USER_ERROR, "目标账号已被合并到其他账号，无法作为合并目标");
        }

        log.info("[merge] 开始合并 source={} → target={}", sourceAccountId, targetAccountId);

        for (String table : SIMPLE_TABLES) {
            int n = jdbcTemplate.update(
                    "UPDATE `" + table + "` SET account_id = ? WHERE account_id = ?",
                    targetAccountId, sourceAccountId);
            if (n > 0) log.info("[merge] {} 移动 {} 行", table, n);
        }

        for (String table : UK_CONFLICT_TABLES) {
            int moved = jdbcTemplate.update(
                    "UPDATE IGNORE `" + table + "` SET account_id = ? WHERE account_id = ?",
                    targetAccountId, sourceAccountId);
            int dropped = jdbcTemplate.update(
                    "DELETE FROM `" + table + "` WHERE account_id = ?",
                    sourceAccountId);
            if (moved + dropped > 0) {
                log.info("[merge] {} 移动 {} 行，丢弃重复 {} 行", table, moved, dropped);
            }
        }

        // source 的历史绑定/认领日志保留审计痕迹；凭证（手机号）不迁移——target 凭证保持不变

        // 会话不合并，强制下线 source（会话按 accountId:deviceId 维度存 Redis）
        java.util.Set<String> sessionKeys = stringRedisTemplate.keys(
                RedisKeyConstants.ACCOUNT_SESSION + sourceAccountId + ":*");
        if (sessionKeys != null && !sessionKeys.isEmpty()) {
            stringRedisTemplate.delete(sessionKeys);
            log.info("[merge] Redis 中 source 账号会话已清除（强制下线），共 {} 台设备", sessionKeys.size());
        }

        // source 标记为已合并 + 禁用（CommonStatus.DISABLED = 0）
        jdbcTemplate.update(
                "UPDATE `sys_account` SET status = 0, merged_into_account_id = ? WHERE id = ?",
                targetAccountId, sourceAccountId);

        log.info("[merge] 合并完成 source={} → target={}", sourceAccountId, targetAccountId);
    }
}
