package com.record.modules.ai.provider;

import java.util.List;
import java.util.Map;

/**
 * 已解析、可直用的供应商运行时视图：密钥已解密、JSON 已反序列化。
 * 由 AiProviderRegistry 从实体行构建，AiGateway 按 configFingerprint 缓存 LangChain4j 客户端。
 */
public record ResolvedAiProvider(
        Long id,
        String scope,              // USER / SYSTEM
        String name,
        String protocol,           // 当前仅 openai-compatible
        String baseUrl,
        String apiKey,             // 解密后明文，仅内存持有
        String chatModel,
        String embeddingModel,
        Integer embeddingDimensions,
        List<AiModelSpec> models,
        Map<String, String> headers,
        Boolean isDefault,
        String configFingerprint   // sha256(protocol|baseUrl|apiKey|headers|模型声明)
) {

    /** 是否声明了向量（embedding）模型 —— RAG 的硬前置条件。 */
    public boolean hasEmbedding() {
        return embeddingModel != null && !embeddingModel.isBlank();
    }

    /** 聊天模型取值：请求显式指定 > 供应商默认 chatModel。都为空返回 null，由调用方报"未配置 chat 模型"。 */
    public String effectiveChatModel(String requested) {
        if (requested != null && !requested.isBlank()) {
            return requested;
        }
        return (chatModel == null || chatModel.isBlank()) ? null : chatModel;
    }
}
