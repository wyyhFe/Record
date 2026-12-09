"""供应商管理 DTO/VO —— 对齐 Java AiProviderSaveRequest / AiProviderTestRequest / AiProviderVO / AiProviderTestVO。"""

from __future__ import annotations

from pydantic import BaseModel, ConfigDict, Field


class AiModelSpecOut(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    id: str = ""
    name: str = ""
    context_window: int | None = Field(default=None, alias="contextWindow")
    max_tokens: int | None = Field(default=None, alias="maxTokens")


class AiProviderSaveRequest(BaseModel):
    """新建/编辑用户级绑定。id 为空新建；apiKey 编辑留空沿用旧 Key。"""

    model_config = ConfigDict(populate_by_name=True)

    id: int | None = None
    name: str = Field(min_length=1)
    protocol: str | None = None
    base_url: str = Field(alias="baseUrl")
    api_key: str | None = Field(default=None, alias="apiKey")
    chat_model: str | None = Field(default=None, alias="chatModel")
    vision_model: str | None = Field(default=None, alias="visionModel")
    embedding_model: str | None = Field(default=None, alias="embeddingModel")
    embedding_dimensions: int | None = Field(default=None, alias="embeddingDimensions")
    models: list[AiModelSpecOut] | None = None
    headers: dict[str, str] | None = None
    is_default: bool | None = Field(default=None, alias="isDefault")
    # 系统级供应商的启用开关（用户级表无此列，仅 admin 保存用）
    enabled: bool | None = Field(default=None)


class AiProviderTestRequest(BaseModel):
    """连通性测试：providerId 传 → 测已保存配置；否则测表单草稿。"""

    model_config = ConfigDict(populate_by_name=True)

    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None
    protocol: str | None = None
    base_url: str | None = Field(default=None, alias="baseUrl")
    api_key: str | None = Field(default=None, alias="apiKey")
    chat_model: str | None = Field(default=None, alias="chatModel")


class AiProviderModelsRequest(BaseModel):
    """拉取厂商可用模型列表：providerId 传 → 用已保存配置；否则用表单草稿。"""

    model_config = ConfigDict(populate_by_name=True)

    provider_id: int | None = Field(default=None, alias="providerId")
    protocol: str | None = None
    base_url: str | None = Field(default=None, alias="baseUrl")
    api_key: str | None = Field(default=None, alias="apiKey")


class AiModelOptionVO(BaseModel):
    """厂商 /models 返回的单个可选模型（下拉项）。"""

    id: str
    name: str


class AiProviderVO(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    id: int
    scope: str
    name: str
    protocol: str
    base_url: str = Field(alias="baseUrl")
    key_hint: str | None = Field(default=None, alias="keyHint")
    has_key: bool = Field(alias="hasKey")
    chat_model: str | None = Field(default=None, alias="chatModel")
    vision_model: str | None = Field(default=None, alias="visionModel")
    embedding_model: str | None = Field(default=None, alias="embeddingModel")
    embedding_dimensions: int | None = Field(default=None, alias="embeddingDimensions")
    models: list[AiModelSpecOut] = []
    headers: dict[str, str] = {}
    is_default: bool | None = Field(default=None, alias="isDefault")
    # 系统级供应商的启用开关（用户级恒为启用 true）
    enabled: bool = True


class AiProviderTestVO(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    ok: bool
    latency_ms: int = Field(alias="latencyMs")
    model: str | None = None
    reply: str | None = None
    error: str | None = None