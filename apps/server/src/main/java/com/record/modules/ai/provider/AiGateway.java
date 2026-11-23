package com.record.modules.ai.provider;

import com.record.common.config.AiProperties;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * AI 业务的唯一模型入口。
 *
 * - 业务侧只认 AiGateway，不直接持有任何 LangChain4j 客户端；
 * - 客户端按 (providerId, scope, model, 参数, 配置指纹) 缓存，供应商配置变更后指纹变化自动重建；
 * - 流式接口把 LangChain4j 回调式 StreamingChatModel 桥接为 Reactor Flux（SSE 继续用 Flux<String>）。
 */
@Component
public class AiGateway {

    private final Map<String, AiProviderProtocol> protocolMap;
    private final AiProperties aiProperties;

    private final ConcurrentHashMap<String, ChatModel> chatModelCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, StreamingChatModel> streamingModelCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, EmbeddingModel> embeddingModelCache = new ConcurrentHashMap<>();

    public AiGateway(List<AiProviderProtocol> protocols, AiProperties aiProperties) {
        this.protocolMap = protocols.stream()
                .collect(java.util.stream.Collectors.toMap(AiProviderProtocol::protocol, Function.identity()));
        this.aiProperties = aiProperties;
    }

    // ———————————————————— 对话（阻塞） ————————————————————

    /**
     * 单轮调用，返回完整文本。供账单分析等非流式场景使用。
     *
     * @throws com.record.common.exception.BusinessException 供应商/模型未配置时
     */
    public String chatText(ResolvedAiProvider provider, String requestedModel,
                           String systemPrompt, String userPrompt) {
        String model = requireChatModel(provider, requestedModel);
        ChatModel client = chatClient(provider, model);
        List<ChatMessage> messages = List.of(SystemMessage.from(systemPrompt), UserMessage.from(userPrompt));
        ChatResponse response = client.chat(messages);
        if (response == null || response.aiMessage() == null || !StringUtils.hasText(response.aiMessage().text())) {
            throw new IllegalStateException("模型未返回任何内容");
        }
        return response.aiMessage().text();
    }

    // ———————————————————— 对话（流式） ————————————————————

    /**
     * 流式调用：把 LangChain4j 回调桥接为 Flux&lt;String&gt;（每个 token 一个事件）。
     * 运行在 boundedElastic 上，兼容阻塞/异步两种上游实现。
     */
    public Flux<String> chatStream(ResolvedAiProvider provider, String requestedModel,
                                   String systemPrompt, String userPrompt) {
        String model = requireChatModel(provider, requestedModel);
        StreamingChatModel client = streamingClient(provider, model);
        List<ChatMessage> messages = List.of(SystemMessage.from(systemPrompt), UserMessage.from(userPrompt));
        return Flux.<String>create(sink -> {
            AtomicLong emitted = new AtomicLong();
            try {
                client.chat(messages, new StreamingChatResponseHandler() {
                    @Override
                    public void onPartialResponse(String token) {
                        if (StringUtils.hasText(token)) {
                            emitted.incrementAndGet();
                            sink.next(token);
                        }
                    }

                    @Override
                    public void onCompleteResponse(ChatResponse response) {
                        String full = response == null || response.aiMessage() == null
                                ? null : response.aiMessage().text();
                        // 兜底：某些网关不吐增量 token，只在结束时给全文
                        if (StringUtils.hasText(full) && emitted.get() == 0) {
                            sink.next(full);
                        }
                        sink.complete();
                    }

                    @Override
                    public void onError(Throwable error) {
                        sink.error(error);
                    }
                });
            } catch (Exception ex) {
                sink.error(ex);
            }
        }, FluxSink.OverflowStrategy.BUFFER)
                .subscribeOn(Schedulers.boundedElastic());
    }

    // ———————————————————— 向量 ————————————————————

    /** 文本向量化。供应商必须已声明 embeddingModel（由 Registry.resolveEmbeddingProvider 保证）。 */
    public float[] embed(ResolvedAiProvider provider, String text) {
        EmbeddingModel client = embeddingClient(provider);
        return client.embed(text).content().vector();
    }

    /** 批量文本向量化（返回顺序与输入一致）。供知识库切片入库使用。 */
    public List<Embedding> embedAll(ResolvedAiProvider provider, List<String> texts) {
        EmbeddingModel client = embeddingClient(provider);
        List<TextSegment> segments = texts.stream().map(TextSegment::from).toList();
        Response<List<Embedding>> response = client.embedAll(segments);
        List<Embedding> embeddings = response != null ? response.content() : null;
        if (embeddings == null || embeddings.size() != texts.size()) {
            throw new IllegalStateException("向量模型返回数量与输入不一致："
                    + (embeddings == null ? 0 : embeddings.size()) + "/" + texts.size());
        }
        return embeddings;
    }

    /** 供应商向量模型的真实维度（用于校验 Milvus collection 维度一致性）。 */
    public int embeddingDimension(ResolvedAiProvider provider) {
        return embeddingClient(provider).dimension();
    }

    // ———————————————————— 内部 ————————————————————

    private String requireChatModel(ResolvedAiProvider provider, String requestedModel) {
        String model = provider.effectiveChatModel(requestedModel);
        if (!StringUtils.hasText(model)) {
            throw new com.record.common.exception.BusinessException(
                    com.record.common.exception.ErrorCode.AI_ERROR,
                    "供应商「" + provider.name() + "」未配置默认聊天模型，请在请求中指定 model 或编辑供应商设置");
        }
        return model;
    }

    private ChatModel chatClient(ResolvedAiProvider provider, String model) {
        String key = clientKey(provider, model, "chat");
        return chatModelCache.computeIfAbsent(key,
                k -> protocol(provider).chatModel(provider, model, chatTemperature(), chatMaxTokens(), chatTimeout()));
    }

    private StreamingChatModel streamingClient(ResolvedAiProvider provider, String model) {
        String key = clientKey(provider, model, "stream");
        return streamingModelCache.computeIfAbsent(key,
                k -> protocol(provider).streamingChatModel(provider, model, chatTemperature(), chatMaxTokens(), chatTimeout()));
    }

    private EmbeddingModel embeddingClient(ResolvedAiProvider provider) {
        if (!provider.hasEmbedding()) {
            throw new com.record.common.exception.BusinessException(
                    com.record.common.exception.ErrorCode.AI_ERROR,
                    "供应商「" + provider.name() + "」未配置向量（embedding）模型，无法向量化");
        }
        String key = clientKey(provider, provider.embeddingModel(), "embed");
        return embeddingModelCache.computeIfAbsent(key,
                k -> protocol(provider).embeddingModel(provider, provider.embeddingModel(), chatTimeout()));
    }

    private AiProviderProtocol protocol(ResolvedAiProvider provider) {
        AiProviderProtocol impl = protocolMap.get(provider.protocol());
        if (impl == null) {
            throw new com.record.common.exception.BusinessException(
                    com.record.common.exception.ErrorCode.AI_ERROR,
                    "不支持的供应商协议：" + provider.protocol());
        }
        return impl;
    }

    private String clientKey(ResolvedAiProvider provider, String model, String kind) {
        AiProperties.Chat chat = aiProperties.getChat();
        return kind + "|" + provider.scope() + "|" + provider.id() + "|" + provider.protocol() + "|"
                + model + "|" + chat.getTemperature() + "|" + chat.getMaxTokens() + "|" + chat.getTimeoutMs() + "|"
                + provider.configFingerprint();
    }

    private Double chatTemperature() {
        return aiProperties.getChat().getTemperature();
    }

    private Integer chatMaxTokens() {
        return aiProperties.getChat().getMaxTokens();
    }

    private Duration chatTimeout() {
        long timeoutMs = aiProperties.getChat().getTimeoutMs() == null ? 60_000L : aiProperties.getChat().getTimeoutMs();
        return Duration.ofMillis(timeoutMs);
    }

    /** 供连通性测试等场景直接构建一个不入缓存的 ChatModel（自定义参数）。 */
    public ChatModel buildChatModel(ResolvedAiProvider provider, String model, Double temperature,
                                    Integer maxTokens, Duration timeout) {
        return protocol(provider).chatModel(provider, model, temperature, maxTokens, timeout);
    }

    /** 供日志使用："DeepSeek(#12)" 形式。 */
    public static String describe(ResolvedAiProvider provider) {
        return provider.name() + "(#" + provider.id() + ")";
    }

    /** 供日志/落库使用的小写协议名。 */
    public static String providerTag(ResolvedAiProvider provider) {
        return provider.protocol() == null ? "unknown" : provider.protocol().toLowerCase();
    }

    Map<String, AiProviderProtocol> protocolMap() {
        return Map.copyOf(protocolMap);
    }
}
