package com.record.modules.ai.provider;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;

import java.time.Duration;

/**
 * 供应商协议 SPI：把 ResolvedAiProvider（协议无关的运行时配置）翻译成 LangChain4j 客户端。
 * 每个协议一个实现类（@Component），AiGateway 按 provider.protocol() 路由。
 * 预留协议：anthropic、ollama —— 新增时只需加实现类，业务代码零改动。
 */
public interface AiProviderProtocol {

    /** 对应实体 protocol 字段的取值，如 "openai-compatible"。 */
    String protocol();

    /** 阻塞式聊天模型。model 已由调用方解析（请求显式指定 > 供应商默认）。 */
    ChatModel chatModel(ResolvedAiProvider provider, String model, Double temperature,
                        Integer maxTokens, Duration timeout);

    /** 流式聊天模型（LangChain4j 回调式，AiGateway 负责桥接成 Reactor Flux）。 */
    StreamingChatModel streamingChatModel(ResolvedAiProvider provider, String model, Double temperature,
                                          Integer maxTokens, Duration timeout);

    /** 向量模型；provider 未声明 embeddingModel 时不应被调用。 */
    EmbeddingModel embeddingModel(ResolvedAiProvider provider, String model, Duration timeout);
}
