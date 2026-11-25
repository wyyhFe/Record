"""模型网关 —— 对齐 Java AiGateway，直连 OpenAI 兼容接口（httpx）。

- chat_text：非流式，返回完整文本
- chat_stream：流式，逐 token 产出；零增量但 final message 有内容时回退发全文
- baseUrl 必须是含 /v1 的完整前缀（如 https://api.deepseek.com/v1），与 Java OpenAiCompatibleProtocol 约定一致；
  本模块在 base_url 末尾补 "/" 后拼接 chat/completions。
"""

from __future__ import annotations

import json
import logging
from collections.abc import Iterator

import httpx

from app.ai.provider_registry import ResolvedAiProvider
from app.common.response import BusinessException, ErrorCode
from app.config import settings

logger = logging.getLogger("record.ai.gateway")


class AiGateway:
    def __init__(self) -> None:
        self._timeout = settings.chat_timeout_seconds

    def provider_tag(self, provider: ResolvedAiProvider) -> str:
        return (provider.protocol or "").lower() or "unknown"

    def require_chat_model(self, provider: ResolvedAiProvider, requested_model: str | None) -> str:
        model = provider.effective_chat_model(requested_model)
        if not model:
            raise BusinessException(
                ErrorCode.AI_ERROR,
                f"供应商「{provider.name}」未配置默认聊天模型，请在请求中指定 model 或编辑供应商设置",
            )
        return model

    def chat_text(
        self,
        provider: ResolvedAiProvider,
        requested_model: str | None,
        system_prompt: str,
        user_prompt: str,
    ) -> str:
        model = self.require_chat_model(provider, requested_model)
        payload = self._build_payload(provider, model, system_prompt, user_prompt, stream=False)
        with self._client(provider) as client:
            data = self._post_json(client, provider, payload)
        content = self._extract_message_content(data)
        if not content:
            raise BusinessException(ErrorCode.AI_ERROR, "AI 返回内容为空")
        return content

    def chat_stream(
        self,
        provider: ResolvedAiProvider,
        requested_model: str | None,
        system_prompt: str,
        user_prompt: str,
    ) -> Iterator[str]:
        """流式产出 token；返回后由调用方判断是否为空回复。"""
        model = self.require_chat_model(provider, requested_model)
        payload = self._build_payload(provider, model, system_prompt, user_prompt, stream=True)
        collected: list[str] = []
        url = self._chat_url(provider)
        with self._client(provider) as client, client.stream("POST", url, json=payload) as response:
            self._raise_for_error(response, provider)
            for chunk in self._iter_sse_tokens(response):
                if chunk is not None:
                    collected.append(chunk)
                    yield chunk
        # 兜底：零增量但 final message 有内容（少数兼容端不吐增量）
        if not collected:
            logger.info("流式零增量，回退到最终 message（provider=%s model=%s）", provider.describe(), model)

    # ── Embeddings（第 3 步 RAG 用，直连 OpenAI 兼容 /embeddings）──

    def embed_all(self, provider: ResolvedAiProvider, texts: list[str]) -> list[list[float]]:
        """批量向量。空输入返回 []。模型取 embedding_model，缺失则报 AI_ERROR。"""
        if not texts:
            return []
        model = provider.embedding_model
        if not model:
            raise BusinessException(
                ErrorCode.AI_ERROR,
                f"供应商「{provider.name}」未配置向量（embedding）模型，无法用于知识库",
            )
        payload: dict[str, object] = {"model": model, "input": texts}
        with self._client(provider) as client:
            data = self._embeddings_post(client, provider, payload)
        rows = data.get("data")
        if not isinstance(rows, list):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 向量响应格式异常")
        vectors: list[list[float]] = []
        for row in rows:
            vec = row.get("embedding") if isinstance(row, dict) else None
            if not isinstance(vec, list):
                raise BusinessException(ErrorCode.AI_ERROR, "AI 向量响应格式异常")
            vectors.append([float(x) for x in vec])
        if len(vectors) != len(texts):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 向量返回数量与输入不一致")
        return vectors

    def embedding_dimension(self, provider: ResolvedAiProvider, sample_text: str = "维度探测") -> int:
        """用一次真实向量探测维度（与供应商声明的 embedding_dimensions 相互校验用）。"""
        vectors = self.embed_all(provider, [sample_text])
        return len(vectors[0]) if vectors else 0

    def test_chat(
        self,
        provider: ResolvedAiProvider,
        model: str,
        system_prompt: str,
        user_prompt: str,
    ) -> str:
        """连通性测试：用测试专用的短超时 + 小 max_tokens 走一次非流式补全（对齐 Java buildChatModel + chat）。"""
        payload = self._build_payload(provider, model, system_prompt, user_prompt, stream=False)
        payload["max_tokens"] = 64  # TEST_MAX_TOKENS，连通性测试只需短回复
        with httpx.Client(
            base_url=self._base_url(provider),
            headers=self._test_headers(provider),
            timeout=15.0,  # TEST_TIMEOUT_SECONDS
        ) as client:
            data = self._post_json(client, provider, payload)
        content = self._extract_message_content(data)
        return content or ""

    def _test_headers(self, provider: ResolvedAiProvider) -> dict[str, str]:
        headers = {"Content-Type": "application/json"}
        if provider.api_key:
            headers["Authorization"] = f"Bearer {provider.api_key}"
        headers.update(provider.headers)
        return headers

    def _embeddings_post(
        self, client: httpx.Client, provider: ResolvedAiProvider, payload: dict[str, object]
    ) -> dict[str, object]:
        with client.stream("POST", "embeddings", json=payload) as response:
            self._raise_for_error(response, provider)
            body = b"".join(response.iter_bytes())
        try:
            parsed: object = json.loads(body.decode("utf-8"))
        except (json.JSONDecodeError, UnicodeDecodeError) as exc:
            raise BusinessException(ErrorCode.AI_ERROR, f"AI 向量响应解析失败：{exc}") from exc
        if not isinstance(parsed, dict):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 向量响应格式异常")
        return parsed

    # ── HTTP 组装 ──
    def _client(self, provider: ResolvedAiProvider) -> httpx.Client:
        headers = {"Content-Type": "application/json"}
        if provider.api_key:
            headers["Authorization"] = f"Bearer {provider.api_key}"
        headers.update(provider.headers)
        return httpx.Client(base_url=self._base_url(provider), headers=headers, timeout=self._timeout)

    @staticmethod
    def _base_url(provider: ResolvedAiProvider) -> str:
        base = provider.base_url.rstrip("/")
        return base + "/"

    def _chat_url(self, provider: ResolvedAiProvider) -> str:
        return "chat/completions"

    def _build_payload(
        self,
        provider: ResolvedAiProvider,
        model: str,
        system_prompt: str,
        user_prompt: str,
        stream: bool,
    ) -> dict[str, object]:
        return {
            "model": model,
            "stream": stream,
            "temperature": settings.chat_temperature,
            "max_tokens": settings.chat_max_tokens,
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt},
            ],
        }

    def _post_json(
        self, client: httpx.Client, provider: ResolvedAiProvider, payload: dict[str, object]
    ) -> dict[str, object]:
        with client.stream("POST", self._chat_url(provider), json=payload) as response:
            self._raise_for_error(response, provider)
            body = b"".join(response.iter_bytes())
        try:
            parsed: object = json.loads(body.decode("utf-8"))
        except (json.JSONDecodeError, UnicodeDecodeError) as exc:
            raise BusinessException(ErrorCode.AI_ERROR, f"AI 响应解析失败：{exc}") from exc
        if not isinstance(parsed, dict):
            raise BusinessException(ErrorCode.AI_ERROR, "AI 响应格式异常")
        return parsed

    def _raise_for_error(self, response: httpx.Response, provider: ResolvedAiProvider) -> None:
        if response.status_code < 400:
            return
        try:
            body = response.read().decode("utf-8")
        except Exception:  # noqa: BLE001
            body = ""
        logger.error("上游 %s 返回 %s：%s", provider.describe(), response.status_code, body[:500])
        raise BusinessException(ErrorCode.AI_ERROR, f"上游模型接口返回 {response.status_code}，请稍后重试")

    def _iter_sse_tokens(self, response: httpx.Response) -> Iterator[str | None]:
        """解析 SSE data: 行，返回 delta.content；结束行返回 None。"""
        for line in response.iter_lines():
            if not line:
                continue
            line = line.strip()
            if not line.startswith("data:"):
                continue
            data = line[5:].strip()
            if not data or data == "[DONE]":
                if data == "[DONE]":
                    return
                continue
            try:
                chunk = json.loads(data)
            except json.JSONDecodeError:
                continue
            token = self._extract_delta(chunk)
            if token:
                yield token

    @staticmethod
    def _extract_delta(chunk: dict[str, object]) -> str | None:
        choices = chunk.get("choices")
        if not choices or not isinstance(choices, list):
            return None
        first = choices[0]
        if not isinstance(first, dict):
            return None
        delta = first.get("delta")
        if isinstance(delta, dict):
            content = delta.get("content")
            if isinstance(content, str) and content:
                return content
        message = first.get("message")
        if isinstance(message, dict):
            content = message.get("content")
            if isinstance(content, str) and content:
                return content
        return None

    @staticmethod
    def _extract_message_content(data: dict[str, object]) -> str | None:
        choices = data.get("choices")
        if not choices or not isinstance(choices, list):
            return None
        first = choices[0]
        if not isinstance(first, dict):
            return None
        message = first.get("message")
        if isinstance(message, dict):
            content = message.get("content")
            if isinstance(content, str) and content:
                return content
        return None


_gateway: AiGateway | None = None


def get_gateway() -> AiGateway:
    if _gateway is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "模型网关未初始化")
    return _gateway


def init_gateway() -> AiGateway:
    global _gateway
    _gateway = AiGateway()
    return _gateway
