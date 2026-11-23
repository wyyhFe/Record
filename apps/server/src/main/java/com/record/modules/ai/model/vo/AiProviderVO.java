package com.record.modules.ai.model.vo;

import com.record.modules.ai.provider.AiModelSpec;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 模型供应商绑定视图。绝不返回 apiKey 明文，只给尾 4 位 hint。
 */
@Data
@Builder
@Schema(description = "模型供应商绑定视图")
public class AiProviderVO {

    @Schema(description = "绑定 ID")
    private Long id;

    @Schema(description = "USER=用户自建绑定 / SYSTEM=系统级共享")
    private String scope;

    @Schema(description = "展示名")
    private String name;

    @Schema(description = "协议")
    private String protocol;

    @Schema(description = "网关地址")
    private String baseUrl;

    @Schema(description = "API Key 尾 4 位，如 sk-***abcd")
    private String keyHint;

    @Schema(description = "是否已配置 API Key")
    private Boolean hasKey;

    @Schema(description = "默认聊天模型")
    private String chatModel;

    @Schema(description = "默认向量（embedding）模型；null 表示不支持知识库")
    private String embeddingModel;

    @Schema(description = "向量维度")
    private Integer embeddingDimensions;

    @Schema(description = "可用模型列表")
    private List<AiModelSpec> models;

    @Schema(description = "自定义请求头")
    private Map<String, String> headers;

    @Schema(description = "是否默认绑定")
    private Boolean isDefault;
}
