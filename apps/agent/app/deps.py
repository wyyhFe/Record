"""FastAPI 依赖：从请求头解析 JWT、做 admin 角色校验。

- get_account_id：验 access token，返回 accountId（绝大多数接口的前置）。
- require_admin：额外查 sys_user_role × sys_role（role.name == "admin"），
  供 Provider 管理等管理端接口使用。角色不在 JWT 里，必须查库（只读业务表）。
"""

from __future__ import annotations

from typing import Annotated

from fastapi import Depends, Header, HTTPException, status
from sqlalchemy.orm import Session

from app.db import get_db
from app.security.jwt import JwtError, parse_token

CREDENTIALS_EXCEPTION = HTTPException(
    status_code=status.HTTP_401_UNAUTHORIZED,
    detail="无效或缺失的访问令牌",
    headers={"WWW-Authenticate": "Bearer"},
)
FORBIDDEN_EXCEPTION = HTTPException(
    status_code=status.HTTP_403_FORBIDDEN,
    detail="需要管理员权限",
)


def get_account_id(
    authorization: Annotated[str | None, Header()] = None,
) -> int:
    """验 Bearer access token，返回 accountId。"""
    if not authorization or not authorization.lower().startswith("bearer "):
        raise CREDENTIALS_EXCEPTION
    token = authorization[7:].strip()
    try:
        payload = parse_token(token)
    except JwtError as exc:
        raise CREDENTIALS_EXCEPTION from exc
    if not payload.is_access:
        # refresh token 不能当 access 用
        raise CREDENTIALS_EXCEPTION
    return payload.account_id


AccountId = Annotated[int, Depends(get_account_id)]


def _is_admin(db: Session, account_id: int) -> bool:
    """只读业务表判断 admin：sys_user_role.accountId → sys_role.name == 'admin'。"""
    from sqlalchemy import text

    row = db.execute(
        text(
            "SELECT 1 FROM sys_user_role ur "
            "JOIN sys_role r ON r.id = ur.role_id "
            "WHERE ur.account_id = :aid AND r.name = 'admin' LIMIT 1"
        ),
        {"aid": account_id},
    ).first()
    return row is not None


def require_admin(
    account_id: AccountId,
    db: Session = Depends(get_db),
) -> int:
    if not _is_admin(db, account_id):
        raise FORBIDDEN_EXCEPTION
    return account_id


AdminId = Annotated[int, Depends(require_admin)]
