package com.record.modules.auth.service;

import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.common.constant.RedisKeyConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Set;

/**
 * Redis 多端会话存取（02-认证契约 §2）。
 * key = record:session:{accountId}:{deviceId}，Hash { sid, refreshToken }，TTL = refreshToken 有效期。
 * 业务请求不读 Redis（JWT 自验证）；本服务只在登录 / refresh / logout / 设备移除 / 重置密码时访问。
 */
@Service
@RequiredArgsConstructor
public class SessionService {

    private final StringRedisTemplate redisTemplate;
    private final com.record.common.config.AppProperties appProperties;

    private Duration sessionTtl() {
        return Duration.ofDays(appProperties.getSecurity().getJwt().getRefreshTokenExpireDays());
    }

    private String key(long accountId, String deviceId) {
        return RedisKeyConstants.ACCOUNT_SESSION + accountId + ":" + deviceId;
    }

    /** 登录/换发时写入会话（覆盖同设备旧会话）。 */
    public void store(long accountId, String deviceId, String sessionId, String refreshToken) {
        redisTemplate.opsForHash().putAll(key(accountId, deviceId), Map.of(
                RedisKeyConstants.SESSION_FIELD_SID, sessionId,
                RedisKeyConstants.SESSION_FIELD_REFRESH_TOKEN, refreshToken
        ));
        redisTemplate.expire(key(accountId, deviceId), sessionTtl());
    }

    /**
     * 校验 refresh 请求并轮换 refreshToken（sid 不变）。
     * 会话不存在 / sid 不符 / refreshToken 与库存不符（重放）→ 40102。
     */
    public void validateAndRotate(long accountId, String deviceId, String sessionId, String oldRefreshToken, String newRefreshToken) {
        String key = key(accountId, deviceId);
        Object storedRefresh = redisTemplate.opsForHash().get(key, RedisKeyConstants.SESSION_FIELD_REFRESH_TOKEN);
        Object storedSid = redisTemplate.opsForHash().get(key, RedisKeyConstants.SESSION_FIELD_SID);
        if (storedRefresh == null || storedSid == null
                || !sessionId.equals(storedSid.toString())
                || !oldRefreshToken.equals(storedRefresh.toString())) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_INVALID);
        }
        redisTemplate.opsForHash().put(key, RedisKeyConstants.SESSION_FIELD_REFRESH_TOKEN, newRefreshToken);
        redisTemplate.expire(key, sessionTtl());
    }

    /** 登出：删除该设备会话。 */
    public void revoke(long accountId, String deviceId) {
        redisTemplate.delete(key(accountId, deviceId));
    }

    /** 踢出账号全部设备的会话（重置密码 / 合并账号用）。 */
    public void revokeAll(long accountId) {
        Set<String> keys = redisTemplate.keys(RedisKeyConstants.ACCOUNT_SESSION + accountId + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}
