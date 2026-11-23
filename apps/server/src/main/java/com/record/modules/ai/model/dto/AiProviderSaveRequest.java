package com.record.modules.ai.model.dto;

import com.record.modules.ai.provider.AiModelSpec;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 新建/编辑用户级模型供应商绑定。
 * apiKey：创建必填；编辑时留空表示沿用已加密存储的旧 Key。
 */
@Data
@Schema(description = "模型供应商绑定保存请求")
public class AiProviderSaveRequest {

    @Schema(description = "绑定 ID（编辑时必传，新建不传）")
    private Long id;

    @NotBlank(message = "名称不能为空")
    @Schema(description = "展示名，如 DeepSeek / OpenRouter / OneAPI")
    private String name;

    @Schema(description = "协议，当前支持 openai-compatible")
    private String protocol;

    @NotBlank(message = "网关地址不能为空")
    @Schema(description = "完整网关前缀（含 /v1 等路径段），如 https://api.deepseek.com/v1")
    private String baseUrl;

    @Schema(description = "API Key：创建必填，编辑留空沿用旧 Key")
    private String apiKey;

    @Schema(description = "默认聊天模型，如 deepseek-chat")
    private String chatModel;

    @Schema(description = "默认向量（embedding）模型；不填则该绑定不支持知识库")
    private String embeddingModel;

    @Schema(description = "向量维度；不填用模型自身默认")
    private Integer embeddingDimensions;

    @Schema(description = "可用模型列表（可选，仅用于前端展示/选择）")
    private List<AiModelSpec> models;

    @Schema(description = "自定义请求头（可选），如 {\"X-Title\":\"LifeRecord\"}")
    private Map<String, String> headers;

    @Schema(description = "是否设为默认绑定")
    private Boolean isDefault;
}
