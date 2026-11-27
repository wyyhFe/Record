"""AI 域路由 —— 对齐 Java AiController（/ai/*）。

agent 侧挂载在 {api_prefix}/ai/*（默认 /agent/ai/*）。JWT 鉴权由 deps.get_account_id 注入。
SSE 端点：provider/model 解析与流式输出全程走 text/event-stream；解析阶段（如未绑定供应商）
抛的业务异常转成 SSE event:error 帧，保持流式契约纯净，前端 onError 才能接住弹窗。
"""

from __future__ import annotations

import json
from collections.abc import Callable, Iterator
from typing import Any

from fastapi import APIRouter
from fastapi.responses import StreamingResponse

from app.ai import service
from app.ai.conversation_store import ConversationStore
from app.ai.gateway import get_gateway
from app.ai.provider_registry import get_registry
from app.ai.schemas import (
    AiChatRequest,
    AiRewriteRequest,
    CreateConversationRequest,
    RenameConversationRequest,
    TagSuggestRequest,
)
from app.common.response import ApiResponse, BusinessException, ErrorCode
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


def _sse_error_frame(exc: BusinessException) -> str:
    """把业务异常包成 SSE error 帧：event:error + data:{code,message}，供前端 onError 弹窗。"""
    payload = json.dumps(
        {"code": int(exc.code), "message": exc.message},
        ensure_ascii=False,
    )
    return f"event: error\ndata: {payload}\n\n"


def _stream_with_resolve(
    account_id: AccountId,
    resolve: Callable[[], tuple[Any, Any]],
    build_gen: Callable[[Any, Any], Iterator[str]],
) -> StreamingResponse:
    """先解析 provider/model，再流式输出；解析阶段抛的业务异常转成 SSE error 帧。

    保证 SSE 端点的错误也走 text/event-stream 契约（而非 HTTP 200 + JSON 信封），
    前端 parseSseBuffer 的 event:error 分支才能接住并弹窗。
    """

    def gen() -> Iterator[str]:
        # 解析阶段：BusinessException → 精确 code；其他异常（冷启动 DB/Redis 未热）也转 SSE，避免逃逸成 JSON。
        try:
            provider, model = resolve()
        except BusinessException as exc:
            yield _sse_error_frame(exc)
            return
        except Exception:  # noqa: BLE001 - 保持流式契约：任何解析期异常都下发 SSE error 帧
            yield _sse_error_frame(
                BusinessException(ErrorCode.SYSTEM_ERROR, "服务初始化中，请稍后重试")
            )
            return
        # 流式阶段：build_gen 内部已兜底上游异常，这里再兜一层（含 Redis 前置调用失败），确保不逃逸。
        try:
            yield from build_gen(provider, model)
        except Exception as exc:  # noqa: BLE001
            yield _sse_error_frame(
                BusinessException(ErrorCode.AI_ERROR, service._describe_stream_error(exc))
            )

    return _sse_response(gen())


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


@router.put("/conversations/{conversation_id}")
def rename_conversation(
    account_id: AccountId, conversation_id: str, req: RenameConversationRequest
) -> dict[str, Any]:
    return ApiResponse.success(
        service.rename_conversation(account_id, conversation_id, req.title)
    )


# ── 流式聊天 / 润写 ──
@router.post("/chat/stream")
def chat_stream(account_id: AccountId, req: AiChatRequest) -> StreamingResponse:
    conversation_id = ConversationStore.normalize_conversation_id(req.conversation_id)

    def resolve() -> tuple[Any, Any]:
        return service.resolve_for_request(get_registry(), get_gateway(), account_id, req.provider_id, req.model)

    def build_gen(provider: Any, model: Any) -> Iterator[str]:
        return service.stream_chat(account_id, provider, model, req.message.strip(), conversation_id, req.model)

    return _stream_with_resolve(account_id, resolve, build_gen)


@router.post("/rewrite/stream")
def rewrite_stream(account_id: AccountId, req: AiRewriteRequest) -> StreamingResponse:
    def resolve() -> tuple[Any, Any]:
        return service.resolve_for_request(get_registry(), get_gateway(), account_id, req.provider_id, req.model)

    def build_gen(provider: Any, model: Any) -> Iterator[str]:
        return service.stream_rewrite(account_id, provider, model, req.text, req.mode or "polish", req.model)

    return _stream_with_resolve(account_id, resolve, build_gen)


# ── AI 推荐标签 ──
@router.post("/tags/suggest")
def tags_suggest(account_id: AccountId, req: TagSuggestRequest) -> dict[str, Any]:
    """按模块（1=日记 2=记账）生成推荐标签。非流式，返回标签名列表。"""
    provider, model = service.resolve_for_request(
        get_registry(), get_gateway(), account_id, req.provider_id, req.model
    )
    tags = service.suggest_tags(
        account_id,
        provider,
        model,
        req.module_type,
        [t for t in req.existing_tags if t and t.strip()],
        req.context,
        req.model,
    )
    return ApiResponse.success({"tags": tags})
