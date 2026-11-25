package com.record.internal;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 内部服务调用鉴权拦截器：校验 X-Internal-Token 头与 app.internal-token 一致。
 *
 * <p>/internal/** 在 SecurityConfig 中 PERMIT_ALL（绕过用户 JWT），改由此拦截器用共享令牌守护，
 * 保证只有持有 INTERNAL_TOKEN 的可信服务（Python agent）能调用。令牌未配置（空）时拒绝所有内部调用，
 * 避免生产环境忘配导致内部接口裸奔。</p>
 */
@Component
public class InternalTokenInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Internal-Token";

    private final String internalToken;

    public InternalTokenInterceptor(@Value("${app.internal-token:}") String internalToken) {
        this.internalToken = internalToken == null ? "" : internalToken.trim();
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!StringUtils.hasText(internalToken)) {
            // 未配置令牌：内部接口直接关闭，返回 403
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":403,\"message\":\"内部接口未启用（未配置 app.internal-token）\",\"data\":null}");
            return false;
        }
        String provided = request.getHeader(HEADER);
        if (!StringUtils.hasText(provided) || !constantTimeEquals(provided.trim(), internalToken)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":401,\"message\":\"内部接口鉴权失败\",\"data\":null}");
            return false;
        }
        return true;
    }

    /** 常量时间比较，避免令牌逐字符时序泄露。 */
    private boolean constantTimeEquals(String a, String b) {
        return java.security.MessageDigest.isEqual(
                a.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                b.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
