"""AI 域服务配置。

与 Java 侧共享同一套 .env / compose 环境变量命名，避免两套心智模型：
- APP_JWT_SECRET：与 Java 完全同一把密钥，agent 自行验签（HS256）。
- MYSQL_*：同一个 MySQL 实例；agent 只管 AI 域表（ai_* / knowledge_*）。
- APP_AI_PROVIDER_KEK：API Key AES-256-GCM 主密钥（沿用 Java 侧思路）。
- MILVUS_HOST：第 3 步 RAG 直连向量库。
"""

from __future__ import annotations

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )

    # ── 服务 ──
    host: str = "0.0.0.0"
    port: int = 8100
    # 所有业务路由挂在这个前缀下（/agent/...），与 edge-nginx / compose 网关约定一致
    api_prefix: str = "/agent"

    # ── 数据库（AI 域表归 agent 管）──
    mysql_host: str = "127.0.0.1"
    mysql_port: int = 3306
    mysql_user: str = "root"
    mysql_password: str = Field(default="")
    mysql_database: str = "recordlife"

    # ── 认证（与 Java 同一把 JWT 密钥）──
    app_jwt_secret: str = Field(default="change-me-change-me-change-me-change-me")
    app_jwt_issuer: str = "life-record"

    # ── Provider API Key 加密主密钥（AES-256-GCM，base64 或原始串）──
    app_ai_provider_kek: str = Field(default="")

    # ── 向量库（第 3 步 RAG 启用）──
    app_ai_vector_enabled: bool = False
    milvus_host: str = "host.docker.internal"
    milvus_port: int = 19530
    milvus_username: str = "root"
    milvus_password: str = Field(default="milvus")
    milvus_database: str = "default"
    milvus_collection: str = "knowledge_chunk_vector"
    milvus_dimension: int = 1536
    milvus_index_type: str = "IVF_FLAT"
    milvus_metric_type: str = "COSINE"

    # ── RAG 检索/切片（对齐 Java application.yaml app.ai.rag）──
    rag_chunk_size: int = 600
    rag_chunk_overlap: int = 100
    rag_top_k: int = 5
    rag_similarity_threshold: float = 0.65
    rag_embedding_dimension: int = 1536

    # ── Redis（会话记忆，与 Java spring.data.redis 同一套实例）──
    redis_host: str = "127.0.0.1"
    redis_port: int = 6379
    redis_password: str = Field(default="")
    redis_db: int = 0

    # ── AI 聊天默认参数（对齐 Java application.yaml app.ai.chat）──
    chat_memory_enabled: bool = True
    chat_max_messages: int = 20
    chat_temperature: float = 0.2
    # 思考型模型（sensenova-6.8 等）思考 token 与输出共享配额，官方建议思考模式 ≥ 4096；
    # 1200 会被推理阶段耗光导致正文为空。Java 侧如同步需改 application.yaml app.ai.chat.max-tokens。
    chat_max_tokens: int = 4096
    chat_timeout_ms: int = 60000

    # ── 跨域写业务表时的 internal 接口令牌（第 5 步起使用）──
    internal_token: str = Field(default="")
    java_internal_base_url: str = "http://server:8080/api"

    # ── 账单分析（对齐 Java application.yaml app.ai.bill-analysis）──
    bill_analysis_max_entries: int = 200
    bill_analysis_default_days: int = 30
    bill_analysis_sample_limit: int = 12
    bill_analysis_summary_max_length: int = 1000

    # ── AI 推荐标签 ──
    tag_suggest_count: int = 12

    # ── LangGraph 图执行路径（Batch 1）──
    # True：聊天走 LangGraph 图；False：保留 gateway 直连旧路径（回归基线开关）。
    graph_chat_enabled: bool = True
    # 图内模型聊天超时（秒）；未配置时回落 chat_timeout_ms。
    graph_chat_timeout_seconds: float = 60.0

    @property
    def chat_timeout_seconds(self) -> float:
        return self.chat_timeout_ms / 1000.0

    @property
    def sqlalchemy_url(self) -> str:
        return (
            f"mysql+pymysql://{self.mysql_user}:{self.mysql_password}"
            f"@{self.mysql_host}:{self.mysql_port}/{self.mysql_database}?charset=utf8mb4"
        )


settings = Settings()
