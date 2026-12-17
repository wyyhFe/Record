"""骨架冒烟测试：应用能起、/agent/health 通、JWT 验签契约与 Java 对齐。"""

from __future__ import annotations

import time

import jwt
from fastapi import Depends
from fastapi.testclient import TestClient

from app.core.config import settings
from app.core.deps import get_account_id
from app.main import app


def _make_token(
    account_id: int = 1,
    typ: str = "access",
    issuer: str | None = None,
    expire: bool = False,
) -> str:
    now = time.time()
    claims: dict[str, object] = {
        "iss": issuer or settings.app_jwt_issuer,
        "iat": now,
        "exp": now - 10 if expire else now + 3600,
        "aid": account_id,
        "did": "dev-1",
        "sid": "sess-1",
        "typ": typ,
    }
    return jwt.encode(claims, settings.app_jwt_secret, algorithm="HS256")


# 一个受保护探针路由，挂在全局 app 上供各用例复用
app.add_api_route(
    "/agent/_whoami",
    lambda aid=Depends(get_account_id): {"aid": aid},
    methods=["GET"],
    name="whoami",
)

client = TestClient(app)
WHOAMI = "/agent/_whoami"


def test_health_up() -> None:
    resp = client.get("/agent/health")
    assert resp.status_code == 200
    body = resp.json()
    assert body["status"] == "UP"
    assert body["service"] == "liferecord-agent"


def test_openapi_mounted_under_prefix() -> None:
    assert client.get("/agent/openapi.json").status_code == 200


def test_missing_token_rejected() -> None:
    assert client.get(WHOAMI).status_code == 401


def test_garbage_token_rejected() -> None:
    resp = client.get(WHOAMI, headers={"Authorization": "Bearer not-a-jwt"})
    assert resp.status_code == 401


def test_valid_access_token_accepted() -> None:
    token = _make_token(account_id=42)
    resp = client.get(WHOAMI, headers={"Authorization": f"Bearer {token}"})
    assert resp.status_code == 200
    assert resp.json()["aid"] == 42


def test_refresh_token_rejected_as_access() -> None:
    token = _make_token(typ="refresh")
    resp = client.get(WHOAMI, headers={"Authorization": f"Bearer {token}"})
    assert resp.status_code == 401


def test_expired_token_rejected() -> None:
    token = _make_token(expire=True)
    resp = client.get(WHOAMI, headers={"Authorization": f"Bearer {token}"})
    assert resp.status_code == 401


def test_wrong_issuer_rejected() -> None:
    token = _make_token(issuer="someone-else")
    resp = client.get(WHOAMI, headers={"Authorization": f"Bearer {token}"})
    assert resp.status_code == 401
