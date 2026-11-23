package com.record.modules.auth.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录设备项（02-认证契约 §8 GET /auth/devices）。
 */
@Data
@Schema(description = "登录设备项")
public class DeviceVO {

    @Schema(description = "设备记录 ID", example = "90001")
    private Long id;

    @Schema(description = "平台 code：1=WEB 2=ADMIN 3=ANDROID 4=DESKTOP", example = "1")
    private Integer platform;

    @Schema(description = "平台展示名", example = "Web")
    private String platformName;

    @Schema(description = "设备名称", example = "iPhone Chrome")
    private String deviceName;

    @Schema(description = "最近登录 IP")
    private String lastIp;

    @Schema(description = "最近登录时间")
    private LocalDateTime lastLoginAt;

    @Schema(description = "是否为当前请求所用设备")
    private Boolean current;
}
