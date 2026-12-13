package com.record.common.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 请求来源信息（IP / UA / 平台），供评论、点赞等记录「谁在哪里发的」。
 * 平台取值对齐 {@link com.record.common.enums.DevicePlatform}：1=WEB 2=ADMIN 3=ANDROID。
 */
public record ClientInfo(String ip, String ua, Integer platform) {

    /** 平台：管理后台。 */
    private static final int PLATFORM_ADMIN = 2;

    /** 平台：H5 用户端。 */
    private static final int PLATFORM_WEB = 1;

    /**
     * 从当前请求上下文解析来源信息。无请求上下文时返回空信息。
     */
    public static ClientInfo fromRequest() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return new ClientInfo(null, null, null);
        }
        HttpServletRequest request = attrs.getRequest();
        return new ClientInfo(
                resolveIp(request),
                truncate(request.getHeader("User-Agent"), 128),
                resolvePlatform(request));
    }

    /** 取客户端 IP：优先代理链头，其次 X-Real-IP，最后 remoteAddr。 */
    private static String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return truncate(comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim(), 64);
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return truncate(real.trim(), 64);
        }
        String remote = request.getRemoteAddr();
        return remote == null ? null : truncate(remote, 64);
    }

    /** 平台：显式头覆盖 &gt; 路径含 /admin = 管理后台 &gt; 默认 H5。 */
    private static Integer resolvePlatform(HttpServletRequest request) {
        String explicit = request.getHeader("X-Client-Platform");
        if (explicit != null && !explicit.isBlank()) {
            try {
                int code = Integer.parseInt(explicit.trim());
                return code >= 1 && code <= 3 ? code : null;
            } catch (NumberFormatException ignored) {
                // 非法头忽略，回退路径判定
            }
        }
        String uri = request.getRequestURI();
        return uri != null && uri.startsWith("/api/admin") ? PLATFORM_ADMIN : PLATFORM_WEB;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
