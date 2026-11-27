"""请求/响应 DTO —— 对齐 Java AiChatRequest / AiRewriteRequest / CreateConversationRequest。"""

from __future__ import annotations

from typing import Any

from pydantic import BaseModel, Field


class AiChatRequest(BaseModel):
    message: str = Field(..., min_length=1, description="消息不能为空")
    conversation_id: str | None = Field(default=None, alias="conversationId")
    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None

    model_config = {"populate_by_name": True}


class AiRewriteRequest(BaseModel):
    text: str = Field(..., min_length=1, max_length=5000, description="待润写内容不能为空")
    mode: str | None = None
    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None

    model_config = {"populate_by_name": True}


class CreateConversationRequest(BaseModel):
    title: str | None = None


class RenameConversationRequest(BaseModel):
    title: str = Field(..., min_length=1, max_length=50, description="会话标题不能为空")


class TagSuggestRequest(BaseModel):
    """AI 推荐标签请求。module_type 1=日记 2=记账（对齐前端 TagModule）。"""

    module_type: int = Field(..., alias="moduleType", description="1=日记 2=记账")
    existing_tags: list[str] = Field(default_factory=list, alias="existingTags")
    context: str | None = Field(default=None, max_length=1500, description="可选的最近记录内容参考")
    provider_id: int | None = Field(default=None, alias="providerId")
    model: str | None = None

    model_config = {"populate_by_name": True}


def ok(data: Any = None) -> dict[str, Any]:
    from app.common.response import ApiResponse

    return ApiResponse.success(data)
