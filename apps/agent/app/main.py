"""FastAPI 应用入口。

所有业务路由挂在 settings.api_prefix（默认 /agent）下，与 edge-nginx /
compose 网关的 /agent/* 转发约定一致。/agent/health 为存活探针。
"""

from __future__ import annotations

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app import __version__
from app.config import settings

app = FastAPI(
    title="lifeRecord AI Agent",
    version=__version__,
    description="AI 域服务：聊天 / 润写 / 账单分析 / RAG / Provider 管理 / 导入 agent",
    # 文档也挂在前缀下，避免与业务路由混淆
    docs_url=f"{settings.api_prefix}/docs",
    redoc_url=None,
    openapi_url=f"{settings.api_prefix}/openapi.json",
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


@app.get(f"{settings.api_prefix}/health", tags=["meta"])
def health() -> dict[str, str]:
    """存活探针（compose healthcheck / 容器内健康检查走这里）。"""
    return {"status": "UP", "service": "liferecord-agent", "version": __version__}


# 后续步骤在这里 include 各域路由：
#   app.include_router(chats.router, prefix=settings.api_prefix)   # 第 2 步
#   app.include_router(knowledge.router, prefix=settings.api_prefix)  # 第 3 步
#   app.include_router(providers.router, prefix=settings.api_prefix)  # 第 4 步
