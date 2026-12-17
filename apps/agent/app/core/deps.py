"""FastAPI 依赖：从请求头解析 JWT、做 admin 角色校验。

- get_account_id：验 access token，返回 accountId（绝大多数接口的前置）。
- require_admin：额外查 sys_account.is_admin，供 Provider 管理等管理端接口使用。
  角色不在 JWT 里，必须查库（只读业务表）。

注意：早期实现查的是 sys_user_role × sys_role，这两张表已随 RBAC 退役从基线移除，
继续用会直接抛 MySQL 1146。管理员判定现在只认 sys_account.is_admin。
"""

from __future__ import annotations

from typing import Annotated

from fastapi import Depends, Header, HTTPException, status
from sqlalchemy.orm import Session

from app.core.db import get_db
from app.core.security.jwt import JwtError, parse_token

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
    """只读 sys_account.is_admin 判断管理员。

    sys_user_role / sys_role 已随 RBAC 退役，不在 V1 基线里，不能再查。
    """
    from sqlalchemy import text

    row = db.execute(
        text("SELECT is_admin FROM sys_account WHERE id = :aid LIMIT 1"),
        {"aid": account_id},
    ).first()
    return bool(row and row[0] == 1)


def require_admin(
    account_id: AccountId,
    db: Session = Depends(get_db),
) -> int:
    if not _is_admin(db, account_id):
        raise FORBIDDEN_EXCEPTION
    return account_id


AdminId = Annotated[int, Depends(require_admin)]
