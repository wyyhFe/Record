package com.record.modules.ai.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 连通性测试请求。两种用法：
 * 1. providerId 传入 → 测试已保存的绑定（可带 model 覆盖默认聊天模型）；
 * 2. providerId 不传 → 测试未保存的表单草稿（baseUrl + apiKey + model 必填）。
 */
@Data
@Schema(description = "模型供应商连通性测试请求")
public class AiProviderTestRequest {

    @Schema(description = "已保存绑定的 ID（走数据库里的配置测试）")
    private Long providerId;

    @Schema(description = "覆盖默认聊天模型")
    private String model;

    @Schema(description = "协议（草稿模式，默认 openai-compatible）")
    private String protocol;

    @Schema(description = "网关地址（草稿模式必填）")
    private String baseUrl;

    @Schema(description = "API Key（草稿模式必填）")
    private String apiKey;

    @Schema(description = "聊天模型（草稿模式必填）")
    private String chatModel;
}
