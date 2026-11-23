package com.record.modules.billmail.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 账单邮箱监听配置 VO。授权码只回显尾 4 位 hint，不回明文。
 */
@Data
@Builder
@Schema(description = "账单邮箱监听配置 VO")
public class BillMailConfigVO {

    @Schema(description = "配置 ID")
    private Long id;

    @Schema(description = "监听的邮箱地址")
    private String email;

    @Schema(description = "授权码尾 4 位 hint，未设置返回 null")
    private String authCodeHint;

    @Schema(description = "监听开关")
    private Boolean enabled;

    @Schema(description = "上次轮询时间")
    private LocalDateTime lastCheckAt;

    @Schema(description = "上次轮询错误摘要")
    private String lastError;
}
