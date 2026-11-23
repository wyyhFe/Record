package com.record.modules.ai.config;

import com.record.common.config.AiProperties;
import dev.langchain4j.store.embedding.milvus.MilvusEmbeddingStore;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus 向量库基础设施：全局唯一的 EmbeddingStore，供知识库模块使用。
 *
 * 与旧 Spring AI 方案不同：这里只建 store，EmbeddingModel 由
 * AiGateway 按用户绑定的供应商动态构建（哪家声明了 embedding 模型就用哪家）。
 *
 * 通过 app.ai.vector.enabled 控制（默认 false）：关闭时本配置整体不装配，
 * 启动不会尝试连接 Milvus，知识库模块按需解析到空会报「向量库未启用」。
 */
@Configuration
@ConditionalOnProperty(name = "app.ai.vector.enabled", havingValue = "true")
public class AiVectorConfig {

    @Bean
    public MilvusEmbeddingStore milvusEmbeddingStore(AiProperties aiProperties) {
        AiProperties.Vector.Milvus cfg = aiProperties.getVector().getMilvus();
        try {
            return MilvusEmbeddingStore.builder()
                    .host(cfg.getHost())
                    .port(cfg.getPort())
                    .username(cfg.getUsername())
                    .password(cfg.getPassword())
                    .databaseName(cfg.getDatabase())
                    .collectionName(cfg.getCollection())
                    .dimension(cfg.getDimension())
                    .indexType(IndexType.valueOf(cfg.getIndexType()))
                    .metricType(MetricType.valueOf(cfg.getMetricType()))
                    .retrieveEmbeddingsOnSearch(cfg.isRetrieveEmbeddingsOnSearch())
                    .build();
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Milvus 向量库连接失败（" + cfg.getHost() + ":" + cfg.getPort() + "）："
                            + e.getMessage()
                            + "。本地没有启动 Milvus 时，请将 app.ai.vector.enabled 设为 false"
                            + "（或环境变量 APP_AI_VECTOR_ENABLED=false）后重启。",
                    e);
        }
    }
}
