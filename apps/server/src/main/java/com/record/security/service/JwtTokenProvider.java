package com.record.security.service;

import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import lombok.Getter;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

/**
 * JWT 签发与解析（账号模型 v2）。
 * Claims 约定（02-认证契约.md）：aid=accountId, did=deviceId, sid=sessionId, typ=access|refresh。
 * 业务请求只验 JWT 签名与过期（不查 Redis）；会话有效性在 refresh/logout 时校验。
 */
@Component
public class JwtTokenProvider {

    public static final String CLAIM_ACCOUNT_ID = "aid";
    public static final String CLAIM_DEVICE_ID = "did";
    public static final String CLAIM_SESSION_ID = "sid";
    public static final String CLAIM_TYPE = "typ";
    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private final com.record.common.config.AppProperties.Security.Jwt jwt;
    private final SecretKey secretKey;

    public JwtTokenProvider(com.record.common.config.AppProperties appProperties) {
        this.jwt = appProperties.getSecurity().getJwt();
        this.secretKey = Keys.hmacShaKeyFor(jwt.getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /** 签发 accessToken（默认 240 分钟，app.security.jwt.access-token-expire-minutes）。 */
    public String createAccessToken(long accountId, String deviceId, String sessionId) {
        return buildToken(accountId, deviceId, sessionId, TYPE_ACCESS, jwt.getAccessTokenExpireMinutes() * 60_000L);
    }

    /** 签发 refreshToken（默认 30 天，app.security.jwt.refresh-token-expire-days）。 */
    public String createRefreshToken(long accountId, String deviceId, String sessionId) {
        return buildToken(accountId, deviceId, sessionId, TYPE_REFRESH, jwt.getRefreshTokenExpireDays() * 86_400_000L);
    }

    private String buildToken(long accountId, String deviceId, String sessionId, String type, long ttlMillis) {
        Date now = new Date();
        return Jwts.builder()
                .issuer(jwt.getIssuer())
                .issuedAt(now)
                .expiration(new Date(now.getTime() + ttlMillis))
                .claim(CLAIM_ACCOUNT_ID, accountId)
                .claim(CLAIM_DEVICE_ID, deviceId)
                .claim(CLAIM_SESSION_ID, sessionId)
                .claim(CLAIM_TYPE, type)
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    /** 解析并验签。签名不符 / 已过期 / 格式非法都抛 40102。 */
    public JwtPayload parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .requireIssuer(jwt.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            Number accountIdClaim = claims.get(CLAIM_ACCOUNT_ID, Number.class);
            String deviceId = claims.get(CLAIM_DEVICE_ID, String.class);
            String sessionId = claims.get(CLAIM_SESSION_ID, String.class);
            String type = claims.get(CLAIM_TYPE, String.class);
            if (accountIdClaim == null || deviceId == null || sessionId == null || type == null) {
                throw new BusinessException(ErrorCode.AUTH_REFRESH_INVALID);
            }
            return new JwtPayload(accountIdClaim.longValue(), deviceId, sessionId, type);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_INVALID);
        }
    }

    /** 解析后的载荷。 */
    @Getter
    public static class JwtPayload {
        private final long accountId;
        private final String deviceId;
        private final String sessionId;
        private final String type;

        public JwtPayload(long accountId, String deviceId, String sessionId, String type) {
            this.accountId = accountId;
            this.deviceId = deviceId;
            this.sessionId = sessionId;
            this.type = type;
        }

        public boolean isRefresh() {
            return TYPE_REFRESH.equals(type);
        }

        public boolean isAccess() {
            return TYPE_ACCESS.equals(type);
        }
    }

    /** 便捷取值（可选语义）。 */
    public Optional<JwtPayload> tryParse(String token) {
        try {
            return Optional.of(parse(token));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
