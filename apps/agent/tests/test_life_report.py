"""生活周报服务的纯函数部分单测：窗口推算 / JSON 容错解析 / 降级。"""

from __future__ import annotations

from datetime import date, timedelta

from app.ai.life_report.report_client import CheckinStat, DiarySummary, MemorialUpcoming, ReportData
from app.ai.life_report.schemas import LifeReportRequest
from app.ai.life_report.service import LifeReportService


def _service() -> LifeReportService:
    # 这些用例只走纯函数路径，依赖对象用不到，传占位
    return LifeReportService(None, None, None)  # type: ignore[arg-type]


def test_resolve_window_week_is_last_full_week() -> None:
    service = _service()
    start, end = service._resolve_window(LifeReportRequest(period="week"))
    today = date.today()
    this_monday = today - timedelta(days=today.weekday())
    assert end == this_monday - timedelta(days=1)
    assert (end - start).days == 6
    assert start.weekday() == 0


def test_resolve_window_month_is_last_full_month() -> None:
    service = _service()
    start, end = service._resolve_window(LifeReportRequest(period="month"))
    first_of_this_month = date.today().replace(day=1)
    assert end == first_of_this_month - timedelta(days=1)
    assert start == end.replace(day=1)


def test_resolve_window_custom_requires_both_dates() -> None:
    import pytest

    from app.core.common.response import BusinessException

    service = _service()
    with pytest.raises(BusinessException):
        service._resolve_window(LifeReportRequest(period="custom", startDate=date(2026, 1, 1)))


def test_extract_json_handles_code_fence() -> None:
    payload = LifeReportService._extract_json(
        '```json\n{"title": "这周", "summary": "还行"}\n```'
    )
    assert payload is not None
    assert payload["title"] == "这周"


def test_extract_json_returns_none_for_garbage() -> None:
    assert LifeReportService._extract_json("抱歉，我无法生成") is None


def test_parse_output_falls_back_when_json_invalid() -> None:
    service = _service()
    data = ReportData(
        diaries=[DiarySummary("标题", "摘要", "2026-12-01", "开心", "晴")],
        checkins=[CheckinStat("背单词", 3, 7, 0.43)],
        memorials=[MemorialUpcoming("生日", "2026-12-20", 11)],
    )
    result = service._parse_output("不是 JSON", "week", date(2026, 12, 1), date(2026, 12, 7), data)
    assert result.diary_count == 1
    assert result.checkin_count == 1
    assert result.memorial_count == 1
    assert result.summary


def test_build_user_prompt_contains_sections() -> None:
    service = _service()
    data = ReportData(
        diaries=[DiarySummary("爬山", "很累但开心", "2026-12-02", "开心", "晴")],
        checkins=[],
        memorials=[],
    )
    prompt = service._build_user_prompt("week", date(2026, 12, 1), date(2026, 12, 7), data)
    assert "【日记】共 1 篇" in prompt
    assert "【打卡】共 0 个任务" in prompt
    assert "爬山" in prompt
