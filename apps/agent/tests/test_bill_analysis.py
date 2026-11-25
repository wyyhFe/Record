"""账单分析窗口/limit 解析 + ledger_client 解析的纯函数单测（不依赖 DB/网络）。

覆盖：year+month 优先、显式区间、start>end 报错、limit 钳制、LedgerType 还原、tag name 抽取。
"""

from __future__ import annotations

from datetime import date
from decimal import Decimal

import pytest

from app.ai import bill_analysis_service as svc
from app.ai import ledger_client as lc
from app.ai.bill_analysis_schemas import BillAnalysisRequest, CategoryAmountVO
from app.common.response import BusinessException
from app.config import settings


def _new_service() -> svc.BillAnalysisService:
    return svc.BillAnalysisService.__new__(svc.BillAnalysisService)


class TestResolveWindow:
    def test_year_month_priority(self) -> None:
        s = _new_service()
        req = BillAnalysisRequest(year=2025, month=2, start_date=date(2024, 1, 1))
        end, start = s._resolve_window(req)
        assert (start, end) == (date(2025, 2, 1), date(2025, 2, 28))  # 平年 28 天

    def test_year_month_leap(self) -> None:
        s = _new_service()
        end, start = s._resolve_window(BillAnalysisRequest(year=2024, month=2))
        assert (start, end) == (date(2024, 2, 1), date(2024, 2, 29))  # 闰年 29 天

    def test_explicit_range(self) -> None:
        s = _new_service()
        end, start = s._resolve_window(
            BillAnalysisRequest(start_date=date(2025, 3, 1), end_date=date(2025, 3, 31))
        )
        assert (start, end) == (date(2025, 3, 1), date(2025, 3, 31))

    def test_start_after_end_rejected(self) -> None:
        s = _new_service()
        with pytest.raises(BusinessException):
            s._resolve_window(
                BillAnalysisRequest(start_date=date(2025, 4, 1), end_date=date(2025, 3, 1))
            )

    def test_default_window_falls_back(self) -> None:
        s = _new_service()
        end, start = s._resolve_window(BillAnalysisRequest())
        assert start <= end
        assert (end - start).days + 1 <= settings.bill_analysis_default_days


class TestResolveLimit:
    def test_none_returns_max(self) -> None:
        s = _new_service()
        assert s._resolve_limit(None) == settings.bill_analysis_max_entries

    def test_clamp_to_max(self) -> None:
        s = _new_service()
        assert s._resolve_limit(settings.bill_analysis_max_entries + 500) == settings.bill_analysis_max_entries

    def test_positive_kept(self) -> None:
        s = _new_service()
        assert s._resolve_limit(5) == 5


class TestAggregation:
    def test_expense_by_category(self) -> None:
        s = _new_service()
        entries = [
            lc.LedgerEntry(1, None, "EXPENSE", 30.0, None, None, ["餐饮"]),
            lc.LedgerEntry(2, None, "EXPENSE", 70.0, None, None, ["餐饮"]),
        ]
        _, _, expense, _ = s._aggregate(entries)
        assert expense["餐饮"] == Decimal("100.00")

    def test_uncategorized_fallback(self) -> None:
        s = _new_service()
        entries = [lc.LedgerEntry(1, None, "EXPENSE", 50.0, None, None, [])]
        _, _, expense, _ = s._aggregate(entries)
        assert "未分类" in expense


class TestCategoryList:
    def test_sorted_desc_with_ratio(self) -> None:
        s = _new_service()
        by_cat: dict[str, Decimal] = {"a": Decimal("10"), "b": Decimal("30")}
        items = s._build_category_list(by_cat, Decimal("40"))
        assert [item.name for item in items] == ["b", "a"]
        assert items[0].ratio == pytest.approx(0.75, abs=0.001)


class TestLedgerClientParsers:
    def test_resolve_type_int_code(self) -> None:
        assert lc._resolve_type(1) == "INCOME"
        assert lc._resolve_type(2) == "EXPENSE"
        assert lc._resolve_type(99) is None

    def test_resolve_type_string_passthrough(self) -> None:
        assert lc._resolve_type("INCOME") == "INCOME"

    def test_resolve_tags_extract_names(self) -> None:
        assert lc._resolve_tags([{"id": 1, "name": "餐饮"}, "交通"]) == ["餐饮", "交通"]

    def test_resolve_tags_none(self) -> None:
        assert lc._resolve_tags(None) == []


class TestCategoryLines:
    def test_empty(self) -> None:
        assert svc.BillAnalysisService._category_lines([]) == "- 无\n"

    def test_ratio_percent(self) -> None:
        lines = svc.BillAnalysisService._category_lines(
            [CategoryAmountVO(name="餐饮", amount=30.0, ratio=0.5)]
        )
        assert "占比=50.00%" in lines
