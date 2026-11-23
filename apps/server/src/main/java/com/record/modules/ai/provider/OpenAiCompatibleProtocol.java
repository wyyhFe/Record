package com.record.modules.ai.provider;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;

/**
 * OpenAI 兼容协议实现：覆盖 DeepSeek / 智谱 / 阿里 DashScope / 各种自建 OneAPI 网关。
 *
 * 约定：baseUrl 必须是"完整前缀"（含 /v1 之类的路径段），LangChain4j 直接在后面拼
 * chat/completions 与 embeddings。引导数据里 DeepSeek 用 https://api.deepseek.com/v1。
 */
@Component
public class OpenAiCompatibleProtocol implements AiProviderProtocol {

    public static final String PROTOCOL = "openai-compatible";

    @Override
    public String protocol() {
        return PROTOCOL;
    }

    @Override
    public ChatModel chatModel(ResolvedAiProvider provider, String model, Double temperature,
                               Integer maxTokens, Duration timeout) {
        OpenAiChatModel.OpenAiChatModelBuilder builder = OpenAiChatModel.builder()
                .baseUrl(normalizeBaseUrl(provider.baseUrl()))
                .apiKey(provider.apiKey())
                .modelName(model)
                .timeout(timeout);
        if (temperature != null) {
            builder.temperature(temperature);
        }
        if (maxTokens != null) {
            builder.maxTokens(maxTokens);
        }
        Map<String, String> headers = provider.headers();
        if (headers != null && !headers.isEmpty()) {
            builder.customHeaders(headers);
        }
        return builder.build();
    }

    @Override
    public StreamingChatModel streamingChatModel(ResolvedAiProvider provider, String model, Double temperature,
                                                 Integer maxTokens, Duration timeout) {
        OpenAiStreamingChatModel.OpenAiStreamingChatModelBuilder builder = OpenAiStreamingChatModel.builder()
                .baseUrl(normalizeBaseUrl(provider.baseUrl()))
                .apiKey(provider.apiKey())
                .modelName(model)
                .timeout(timeout);
        if (temperature != null) {
            builder.temperature(temperature);
        }
        if (maxTokens != null) {
            builder.maxTokens(maxTokens);
        }
        Map<String, String> headers = provider.headers();
        if (headers != null && !headers.isEmpty()) {
            builder.customHeaders(headers);
        }
        return builder.build();
    }

    @Override
    public EmbeddingModel embeddingModel(ResolvedAiProvider provider, String model, Duration timeout) {
        OpenAiEmbeddingModel.OpenAiEmbeddingModelBuilder builder = OpenAiEmbeddingModel.builder()
                .baseUrl(normalizeBaseUrl(provider.baseUrl()))
                .apiKey(provider.apiKey())
                .modelName(model)
                .timeout(timeout);
        if (provider.embeddingDimensions() != null && provider.embeddingDimensions() > 0) {
            builder.dimensions(provider.embeddingDimensions());
        }
        Map<String, String> headers = provider.headers();
        if (headers != null && !headers.isEmpty()) {
            builder.customHeaders(headers);
        }
        return builder.build();
    }

    /** 补全末尾斜杠，LangChain4j 按 baseUrl + "chat/completions" 直接拼接。 */
    static String normalizeBaseUrl(String baseUrl) {
        String url = baseUrl == null ? "" : baseUrl.trim();
        if (!url.endsWith("/")) {
            url = url + "/";
        }
        return url;
    }
}
