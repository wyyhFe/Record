package com.record.modules.auth.model;

import com.record.common.enums.DevicePlatform;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 登录设备上下文（Controller 从请求头组装）。
 * 头约定（02-认证契约 §2）：
 * X-Client-Device = 设备 UUID（登录可不带，服务端生成；refresh/logout 必带）
 * X-Client-Platform = WEB / ADMIN / ANDROID / DESKTOP（默认 WEB）
 * X-Client-Device-Name = 设备名（可选，如 iPhone Chrome）
 */
@Data
@Builder
@Schema(description = "登录设备上下文")
public class DeviceContext {

    @Schema(description = "设备 UUID（客户端持久化）")
    private String deviceId;

    @Schema(description = "平台", example = "WEB")
    private DevicePlatform platform;

    @Schema(description = "设备名")
    private String deviceName;

    @Schema(description = "登录 IP")
    private String ip;

    @Schema(description = "User-Agent 原文")
    private String userAgent;
}
