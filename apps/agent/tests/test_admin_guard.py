"""admin 判定：只认 sys_account.is_admin，不再查已退役的 sys_user_role / sys_role。"""

from __future__ import annotations

from collections.abc import Sequence
from typing import Any

from app.core.deps import _is_admin


class _FakeResult:
    def __init__(self, row: tuple[int] | None) -> None:
        self._row = row

    def first(self) -> tuple[int] | None:
        return self._row


class _FakeSession:
    def __init__(self, row: tuple[int] | None) -> None:
        self._row = row
        self.statements: list[str] = []

    def execute(self, statement: Any, params: dict[str, Any] | None = None) -> _FakeResult:
        self.statements.append(str(statement))
        return _FakeResult(self._row)


def _run(row: tuple[int] | None) -> tuple[bool, Sequence[str]]:
    session = _FakeSession(row)
    result = _is_admin(session, 42)  # type: ignore[arg-type]
    return result, session.statements


def test_is_admin_true_when_flag_is_one() -> None:
    result, _ = _run((1,))
    assert result is True


def test_is_admin_false_when_flag_is_zero() -> None:
    result, _ = _run((0,))
    assert result is False


def test_is_admin_false_when_account_missing() -> None:
    result, _ = _run(None)
    assert result is False


def test_is_admin_reads_sys_account_not_retired_rbac_tables() -> None:
    _, statements = _run((1,))
    assert len(statements) == 1
    sql = statements[0]
    assert "sys_account" in sql
    assert "is_admin" in sql
    assert "sys_user_role" not in sql
    assert "sys_role" not in sql
