"""FastAPI 应用入口。

所有业务路由挂在 settings.api_prefix（默认 /agent）下，与 edge-nginx /
compose 网关的 /agent/* 转发约定一致。/agent/health 为存活探针。
"""

from __future__ import annotations

from collections.abc import AsyncIterator
from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app import __version__
from app.ai import service
from app.ai.admin_provider_router import router as admin_provider_router
from app.ai.bill_analysis_router import router as bill_analysis_router
from app.ai.bill_analysis_service import init_bill_analysis_service
from app.ai.conversation_store import init_store
from app.ai.gateway import init_gateway
from app.ai.ledger_client import init_ledger_client
from app.ai.life_report_router import router as life_report_router
from app.ai.life_report_service import init_life_report_service
from app.ai.provider_registry import init_registry
from app.ai.provider_router import router as provider_router
from app.ai.provider_service import init_provider_service
from app.ai.report_client import init_report_client
from app.ai.router import router as ai_router
from app.ai.vision_router import router as vision_router
from app.ai.vision_service import init_vision_service
from app.common.response import register_exception_handlers
from app.config import settings
from app.db import SessionLocal
from app.knowledge.router import router as knowledge_router
from app.knowledge.service import init_knowledge_service


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
    # 初始化供应商解析器 / 网关 / 会话存储 / 调用日志的 DB 会话工厂
    registry = init_registry(SessionLocal)
    gateway = init_gateway()
    service.set_session_factory(SessionLocal)
    init_knowledge_service(registry, gateway)
    init_provider_service(SessionLocal, registry, gateway)
    # 账单分析依赖 Java 内部只读接口（ledger_client）
    ledger_client = init_ledger_client()
    init_bill_analysis_service(SessionLocal, registry, gateway, ledger_client)
    # 生活周报/月报复用同一套跨域只读通道（report_client）
    report_client = init_report_client()
    init_life_report_service(SessionLocal, registry, gateway, report_client)
    # 拍照 OCR 记账走视觉模型（provider.vision_model）
    init_vision_service(registry, gateway, SessionLocal)
    try:
        init_store()  # Redis 未就绪时不阻断启动（会话功能运行时报错）
    except Exception:  # noqa: BLE001
        import logging

        logging.getLogger("record.ai").warning("Redis 会话存储初始化失败，会话功能暂不可用")
    yield


app = FastAPI(
    title="lifeRecord AI Agent",
    version=__version__,
    description="AI 域服务：聊天 / 润写 / 账单分析 / RAG / Provider 管理 / 导入 agent",
    # 文档也挂在前缀下，避免与业务路由混淆
    docs_url=f"{settings.api_prefix}/docs",
    redoc_url=None,
    openapi_url=f"{settings.api_prefix}/openapi.json",
    lifespan=lifespan,
)

# 生产同源反代下其实用不到 CORS，但本地 dev 直连（web/admin dev server）
# 时保留域名兜底；与 Java 侧 CORS_ALLOWED_ORIGIN_PATTERNS 语义一致。
# 注意：Starlette 的 CORSMiddleware 用 allow_origin_regex（不是 allow_origin_patterns）。
app.add_middleware(
    CORSMiddleware,
    allow_origin_regex=".*",
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

register_exception_handlers(app)
app.include_router(ai_router, prefix=settings.api_prefix)
app.include_router(knowledge_router, prefix=settings.api_prefix)
app.include_router(provider_router, prefix=settings.api_prefix)
app.include_router(admin_provider_router, prefix=settings.api_prefix)
app.include_router(bill_analysis_router, prefix=settings.api_prefix)
app.include_router(life_report_router, prefix=settings.api_prefix)
app.include_router(vision_router, prefix=settings.api_prefix)


@app.get(f"{settings.api_prefix}/health", tags=["meta"])
def health() -> dict[str, str]:
    """存活探针（compose healthcheck / 容器内健康检查走这里）。"""
    return {"status": "UP", "service": "liferecord-agent", "version": __version__}
