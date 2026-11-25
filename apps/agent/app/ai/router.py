"""AI 域路由 —— 对齐 Java AiController（/ai/*）。

agent 侧挂载在 {api_prefix}/ai/*（默认 /agent/ai/*）。JWT 鉴权由 deps.get_account_id 注入。
SSE 端点：先同步解析 provider/model（未绑定抛 JSON 信封错误），再返回 StreamingResponse。
"""

from __future__ import annotations

from collections.abc import Iterator
from typing import Any

from fastapi import APIRouter
from fastapi.responses import StreamingResponse

from app.ai import service
from app.ai.conversation_store import ConversationStore
from app.ai.gateway import get_gateway
from app.ai.provider_registry import get_registry
from app.ai.schemas import AiChatRequest, AiRewriteRequest, CreateConversationRequest
from app.common.response import ApiResponse
from app.deps import AccountId

router = APIRouter(prefix="/ai", tags=["ai"])


def _sse_response(generator: Iterator[str]) -> StreamingResponse:
    return StreamingResponse(
        generator,
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no",  # 关闭 nginx 缓冲，保证逐 token 下发
        },
    )


# ── 会话 CRUD ──
@router.get("/conversations")
def list_conversations(account_id: AccountId) -> dict[str, Any]:
    return ApiResponse.success(service.list_conversations(account_id))


@router.post("/conversations")
def create_conversation(account_id: AccountId, req: CreateConversationRequest | None = None) -> dict[str, Any]:
    title = req.title if req else None
    return ApiResponse.success(service.create_conversation(account_id, title))


@router.get("/conversations/{conversation_id}/messages")
def list_messages(account_id: AccountId, conversation_id: str) -> dict[str, Any]:
    return ApiResponse.success(service.list_conversation_messages(account_id, conversation_id))


@router.delete("/conversations/{conversation_id}")
def delete_conversation(account_id: AccountId, conversation_id: str) -> dict[str, Any]:
    return ApiResponse.success(service.delete_conversation(account_id, conversation_id))


# ── 流式聊天 / 润写 ──
@router.post("/chat/stream")
def chat_stream(account_id: AccountId, req: AiChatRequest) -> StreamingResponse:
    provider, model = service.resolve_for_request(get_registry(), get_gateway(), account_id, req.provider_id, req.model)
    conversation_id = ConversationStore.normalize_conversation_id(req.conversation_id)
    gen = service.stream_chat(account_id, provider, model, req.message.strip(), conversation_id, req.model)
    return _sse_response(gen)


@router.post("/rewrite/stream")
def rewrite_stream(account_id: AccountId, req: AiRewriteRequest) -> StreamingResponse:
    provider, model = service.resolve_for_request(get_registry(), get_gateway(), account_id, req.provider_id, req.model)
    gen = service.stream_rewrite(account_id, provider, model, req.text, req.mode or "polish", req.model)
    return _sse_response(gen)
