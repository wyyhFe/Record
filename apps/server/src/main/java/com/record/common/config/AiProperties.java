package com.record.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 业务配置。
 * 模型供应商连接参数已迁移到数据库（biz_ai_provider / biz_ai_user_provider，用户可自助绑定），
 * 这里只保留业务默认值、风控阈值与基础设施（Milvus / 启动引导）配置。
 */
@Data
@ConfigurationProperties(prefix = "app.ai")
public class AiProperties {

    /**
     * 默认系统提示词。
     */
    private String systemPrompt;

    private Chat chat = new Chat();
    private BillAnalysis billAnalysis = new BillAnalysis();
    private Rag rag = new Rag();

    /** 向量库（Milvus）连接配置：构建全局唯一的 EmbeddingStore。 */
    private Vector vector = new Vector();

    /** 启动引导：为管理员账号预置一条 DeepSeek 绑定（幂等，仅当该账号无任何绑定时）。 */
    private Bootstrap bootstrap = new Bootstrap();

    @Data
    public static class Chat {
        /**
         * 是否开启多轮会话记忆。
         */
        private boolean memoryEnabled = true;

        /**
         * 单个会话最多保留的消息条数。
         */
        private int maxMessages = 20;

        /**
         * 采样温度。
         */
        private Double temperature = 0.2;

        /**
         * 单次生成的最大 token 数。
         */
        private Integer maxTokens = 1200;

        /**
         * 模型调用超时（毫秒）。
         */
        private Long timeoutMs = 60000L;
    }

    @Data
    public static class BillAnalysis {
        /**
         * 单次分析最大账单条数，防止 prompt 过大。
         */
        private int maxEntries = 200;

        /**
         * 默认分析时间窗口，单位天。
         */
        private int defaultDays = 30;

        /**
         * 账单分析系统提示词。
         */
        private String systemPrompt;
    }

    @Data
    public static class Rag {
        /**
         * 是否启用 RAG 知识库问答。
         */
        private boolean enabled = true;

        /**
         * 检索返回的最相关切片数量。
         */
        private int topK = 5;

        /**
         * 相似度阈值，低于此值的切片不纳入上下文。
         */
        private double similarityThreshold = 0.65;

        /**
         * 切片目标字符数。
         */
        private int chunkSize = 600;

        /**
         * 切片重叠字符数。
         */
        private int chunkOverlap = 100;

        /**
         * Embedding 向量维度（必须与 Milvus collection 一致）。
         */
        private int embeddingDimension = 1536;
    }

    @Data
    public static class Vector {
        private Milvus milvus = new Milvus();

        @Data
        public static class Milvus {
            private String host = "127.0.0.1";
            private Integer port = 19530;
            private String username = "root";
            private String password = "milvus";
            private String database = "default";
            private String collection = "knowledge_chunk_vector";
            /** collection 维度，必须与所用 embedding 模型输出维度一致。 */
            private Integer dimension = 1536;
            /** IVF_FLAT / FLAT 等，见 io.milvus.param.IndexType。 */
            private String indexType = "IVF_FLAT";
            /** COSINE / IP / L2，见 io.milvus.param.MetricType。 */
            private String metricType = "COSINE";
            /** 检索时是否把向量原样带回（false 更省带宽）。 */
            private boolean retrieveEmbeddingsOnSearch = false;
        }
    }

    @Data
    public static class Bootstrap {
        /**
         * 是否启用管理员预置绑定。
         */
        private boolean enabled = true;

        private Deepseek deepseek = new Deepseek();

        @Data
        public static class Deepseek {
            /** 管理员账号的 DeepSeek API Key；为空则跳过引导。 */
            private String apiKey;
            private String baseUrl = "https://api.deepseek.com/v1";
            private String chatModel = "deepseek-chat";
        }
    }
}
