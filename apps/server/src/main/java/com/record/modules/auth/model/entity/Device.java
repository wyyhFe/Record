package com.record.modules.auth.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.DevicePlatform;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 登录设备实体（sys_device）：多端会话锚点。
 * Redis 会话 key = record:session:{accountId}:{deviceId}（永不落库的会话数据存 Redis）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_device")
@Schema(description = "登录设备实体")
public class Device extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "账号 ID")
    private Long accountId;

    @Schema(description = "设备标识（客户端生成 UUID，登录时携带）")
    private String deviceKey;

    @Schema(description = "设备名称（如 iPhone Chrome）")
    private String deviceName;

    @Schema(description = "平台", example = "1")
    private DevicePlatform platform;

    @Schema(description = "最近登录时间")
    private LocalDateTime lastLoginAt;

    @Schema(description = "最近登录 IP（IPv6 最长 45）")
    private String lastIp;

    @Schema(description = "User-Agent 原文（登录追溯用，最多 256 字符）")
    private String userAgent;

    @Schema(description = "状态：禁用后该设备会话失效", example = "1")
    private CommonStatus status;
}
