package com.record.modules.ai.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "AI 润写请求")
public class AiRewriteRequest {

    @NotBlank(message = "待润写内容不能为空")
    @Size(max = 5000, message = "待润写内容不能超过 5000 字")
    @Schema(description = "待润写原文", requiredMode = Schema.RequiredMode.REQUIRED)
    private String text;

    @Schema(description = "润写风格：polish 润色 / expand 扩写 / shorten 缩写", example = "polish")
    private String mode;

    @Schema(description = "模型供应商 ID，不传则用当前用户的默认绑定")
    private Long providerId;

    @Schema(description = "模型名，不传则用供应商配置的默认聊天模型", example = "deepseek-chat")
    private String model;
}
