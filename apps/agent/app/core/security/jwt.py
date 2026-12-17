"""认证工具：与 Java 侧同一把 APP_JWT_SECRET（HS256）自行验签。

JWT 契约（与 Java JwtTokenProvider 对齐）：
- 算法 HS256，issuer = life-record；
- claims：aid=accountId, did=deviceId, sid=sessionId, typ=access|refresh；
- 业务请求只验签名与过期（不查 Redis 会话）。
"""

from __future__ import annotations

from dataclasses import dataclass

import jwt

from app.core.config import settings


@dataclass(frozen=True)
class JwtPayload:
    account_id: int
    device_id: str
    session_id: str
    typ: str

    @property
    def is_access(self) -> bool:
        return self.typ == "access"


class JwtError(Exception):
    """签名不符 / 已过期 / 格式非法。"""


def parse_token(token: str) -> JwtPayload:
    try:
        claims = jwt.decode(
            token,
            settings.app_jwt_secret,
            algorithms=["HS256"],
            issuer=settings.app_jwt_issuer,
            options={"require": ["exp", "aid", "did", "sid", "typ"]},
        )
    except jwt.PyJWTError as exc:
        raise JwtError(str(exc)) from exc

    account_id = claims.get("aid")
    device_id = claims.get("did")
    session_id = claims.get("sid")
    typ = claims.get("typ")
    if account_id is None or device_id is None or session_id is None or typ is None:
        raise JwtError("missing required claims")
    return JwtPayload(
        account_id=int(account_id),
        device_id=str(device_id),
        session_id=str(session_id),
        typ=str(typ),
    )
