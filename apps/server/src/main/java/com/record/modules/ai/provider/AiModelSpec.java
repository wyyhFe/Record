package com.record.modules.ai.provider;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 供应商声明的一个可用模型（参照 DSH providers[].models 的形状）。
 * 以 JSON 存在 biz_ai_provider.models_json / biz_ai_user_provider.models_json 列里。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiModelSpec(
        String id,
        String name,
        Integer contextWindow,
        Integer maxTokens
) {
}
