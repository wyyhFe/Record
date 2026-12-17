"""ApiResponse 信封 + 错误码 + 业务异常（对齐 Java ApiResponse / ErrorCode / BusinessException）。

Java 约定：所有接口 HTTP 200，业务成败用信封里的 code 表达（0=成功）；
GlobalExceptionHandler 把 BusinessException 映射为 HTTP 200 + ApiResponse.failure(code, message)。
agent 侧保持一致，前端 request() 才能无缝切换。
"""

from __future__ import annotations

from datetime import datetime
from enum import IntEnum
from typing import Any

from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException


class ErrorCode(IntEnum):
    """对齐 Java com.record.common.exception.ErrorCode（只列 agent 用到的）。"""

    OK = 0
    NOT_FOUND = 404
    BAD_REQUEST = 400
    UNAUTHORIZED = 401
    FORBIDDEN = 403
    SYSTEM_ERROR = 500
    AI_ERROR = 50010
    AI_PROVIDER_NOT_BOUND = 50011
    AI_PROVIDER_MODELS_UNSUPPORTED = 50012
    KNOWLEDGE_ERROR = 49010


_DEFAULT_MESSAGES: dict[ErrorCode, str] = {
    ErrorCode.OK: "OK",
    ErrorCode.NOT_FOUND: "资源不存在",
    ErrorCode.BAD_REQUEST: "请求参数错误",
    ErrorCode.UNAUTHORIZED: "未登录或登录已过期",
    ErrorCode.FORBIDDEN: "无权限",
    ErrorCode.SYSTEM_ERROR: "服务器内部错误",
    ErrorCode.AI_ERROR: "AI 服务异常",
    ErrorCode.AI_PROVIDER_NOT_BOUND: "未绑定模型供应商",
    ErrorCode.AI_PROVIDER_MODELS_UNSUPPORTED: "该厂商未提供模型列表接口，请手动填写模型名",
    ErrorCode.KNOWLEDGE_ERROR: "知识库业务异常",
}


class ApiResponse:
    """信封构造器：{code, message, data, timestamp}，对齐 Java ApiResponse。"""

    @staticmethod
    def success(data: Any = None) -> dict[str, Any]:
        return {
            "code": ErrorCode.OK,
            "message": "OK",
            "data": data,
            "timestamp": datetime.now().isoformat(timespec="seconds"),
        }

    @staticmethod
    def failure(code: int, message: str | None) -> dict[str, Any]:
        return {
            "code": code,
            "message": message or "ERROR",
            "data": None,
            "timestamp": datetime.now().isoformat(timespec="seconds"),
        }


class BusinessException(Exception):
    """对齐 Java BusinessException：携带 ErrorCode + 可覆盖消息；被全局 handler 转成 HTTP 200 信封。"""

    def __init__(self, error_code: ErrorCode, message: str | None = None) -> None:
        self.code = int(error_code)
        self.message = message or _DEFAULT_MESSAGES.get(error_code, "ERROR")
        super().__init__(self.message)


def register_exception_handlers(app: FastAPI) -> None:
    """把 BusinessException / HTTPException / 通用异常映射为 ApiResponse 信封（对齐 Java GlobalExceptionHandler）。"""

    @app.exception_handler(BusinessException)
    async def _handle_business(_: Request, exc: BusinessException) -> JSONResponse:
        return JSONResponse(status_code=200, content=ApiResponse.failure(exc.code, exc.message))

    @app.exception_handler(StarletteHTTPException)
    async def _handle_http_exception(_: Request, exc: StarletteHTTPException) -> JSONResponse:
        # FastAPI 默认把 HTTPException 渲染成 {"detail": ...}，与 Java ApiResponse 信封不一致，
        # 前端 agentHttp 解析 code 会失败。这里统一转成 ApiResponse.failure(status_code, detail)。
        # 注意保留真实 HTTP 状态码（401/403）：前端 401 拦截器要靠状态码触发 token 刷新，不能压成 200。
        message = exc.detail if isinstance(exc.detail, str) else "请求失败"
        return JSONResponse(status_code=exc.status_code, content=ApiResponse.failure(exc.status_code, message))

    @app.exception_handler(Exception)
    async def _handle_generic(_: Request, exc: Exception) -> JSONResponse:
        # 兜底：任何未捕获异常统一成 SYSTEM_ERROR 信封，避免泄漏堆栈给前端
        return JSONResponse(status_code=200, content=ApiResponse.failure(ErrorCode.SYSTEM_ERROR, "服务器内部错误"))
