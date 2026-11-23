package com.record.modules.auth.web;

import com.record.common.enums.DevicePlatform;
import com.record.modules.auth.model.DeviceContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 从请求头解析设备上下文（02-认证契约：X-Client-Device 必带，X-Client-Platform / X-Client-Device-Name 可选）。
 * IP 优先取 X-Forwarded-For 第一段（nginx 反代场景），回退 remoteAddr。
 */
@Component
public class DeviceContextResolver {

    private static final String HEADER_DEVICE = "X-Client-Device";
    private static final String HEADER_PLATFORM = "X-Client-Platform";
    private static final String HEADER_DEVICE_NAME = "X-Client-Device-Name";
    private static final String HEADER_FORWARDED = "X-Forwarded-For";

    public DeviceContext resolve(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        return DeviceContext.builder()
                .deviceId(trimToNull(request.getHeader(HEADER_DEVICE)))
                .platform(resolvePlatform(request.getHeader(HEADER_PLATFORM)))
                .deviceName(trimToLength(request.getHeader(HEADER_DEVICE_NAME), 64))
                .ip(resolveIp(request))
                .userAgent(trimToLength(request.getHeader("User-Agent"), 256))
                .build();
    }

    private DevicePlatform resolvePlatform(String header) {
        if (!StringUtils.hasText(header)) {
            return DevicePlatform.WEB;
        }
        try {
            return DevicePlatform.valueOf(header.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return DevicePlatform.WEB;
        }
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader(HEADER_FORWARDED);
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String trimToLength(String value, int maxLength) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }
}
