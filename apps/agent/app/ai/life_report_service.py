"""生活周报/月报服务 —— 聚合日记 + 打卡 + 纪念日，调模型产出结构化回顾。

链路：Java 内部只读接口拉三类数据（report_client）→ 拼 prompt → 模型出 JSON →
解析（失败降级 fallback）→ 写 biz_ai_life_report 历史 + biz_ai_call_log。

与 bill_analysis_service 同一形态：确定性任务走独立 service，不进 LangGraph
（不需要 LLM 自主选工具），也复用它的降级策略——模型失败不给前端裸异常。
"""

from __future__ import annotations

import json
import logging
import re
import time
from collections.abc import Callable
from datetime import date, datetime, timedelta
from typing import Any

from app.ai import call_log
from app.ai.gateway import AiGateway
from app.ai.life_report_schemas import (
    LifeReportHistoryItem,
    LifeReportRequest,
    LifeReportResponse,
)
from app.ai.prompts_loader import PROMPTS_DIR
from app.ai.provider_registry import AiProviderRegistry, ResolvedAiProvider
from app.ai.report_client import ReportClient, ReportData
from app.common.response import BusinessException, ErrorCode

logger = logging.getLogger("record.ai.report")

_LIFE_REPORT_PROMPT_PATH = PROMPTS_DIR / "life-report" / "system.md"
_DEFAULT_SYSTEM_PROMPT = "你是生活回顾助手，根据用户记录写一份温和具体的周报/月报。"

# 报告落库的 summary 截断长度（列表展示用）
_SUMMARY_MAX_LEN = 500
# 单次最多喂给模型的日记条数（防止上下文膨胀）
_MAX_DIARY_IN_PROMPT = 60
# 纪念日预览天数
_MEMORIAL_PREVIEW_DAYS = 30


class LifeReportService:
    def __init__(
        self,
        session_factory: Callable[[], Any],
        registry: AiProviderRegistry,
        gateway: AiGateway,
        report_client: ReportClient,
    ) -> None:
        self._session_factory = session_factory
        self._registry = registry
        self._gateway = gateway
        self._report = report_client

    # ── 主入口 ──
    def generate(self, user_id: int, request: LifeReportRequest) -> LifeReportResponse:
        start_time = time.monotonic()
        start_date, end_date = self._resolve_window(request)

        data = self._report.collect(user_id, start_date, end_date, _MEMORIAL_PREVIEW_DAYS)

        error_message: str | None = None
        provider: ResolvedAiProvider | None = None
        model: str | None = None
        try:
            provider = self._registry.resolve_chat_provider(user_id, request.provider_id)
            model = self._gateway.require_chat_model(provider, request.model)
            reply = self._gateway.chat_text(
                provider,
                request.model,
                self._load_system_prompt(),
                self._build_user_prompt(request.period, start_date, end_date, data),
            )
            output = self._parse_output(reply, request.period, start_date, end_date, data)
        except BusinessException as exc:
            error_message = exc.message
            output = self._fallback(request.period, start_date, end_date, data, error_message)
        except Exception as exc:  # noqa: BLE001 - 降级不抛
            error_message = str(exc) or exc.__class__.__name__
            output = self._fallback(request.period, start_date, end_date, data, error_message)

        output.provider = provider.describe() if provider else None
        output.model = model

        record_id: str | None = None
        try:
            record_id = self._insert_record(user_id, output)
            output.id = record_id
        except Exception:  # noqa: BLE001
            logger.exception("写入生活报告历史失败")

        call_log.save_bill_analysis_call_log(  # 复用同一 scene 口径的通用调用日志
            self._session_factory,
            user_id=user_id,
            provider_tag=self._gateway.provider_tag(provider) if provider else None,
            model=model,
            success=error_message is None,
            duration_ms=int((time.monotonic() - start_time) * 1000),
            error_message=call_log.short_error_message(error_message),
        )
        return output

    # ── 窗口推算 ──
    def _resolve_window(self, request: LifeReportRequest) -> tuple[date, date]:
        today = date.today()
        if request.period == "custom":
            if not request.start_date or not request.end_date:
                raise BusinessException(ErrorCode.SYSTEM_ERROR, "自定义区间需要同时提供 startDate 与 endDate")
            if request.start_date > request.end_date:
                raise BusinessException(ErrorCode.SYSTEM_ERROR, "startDate 不能晚于 endDate")
            return request.start_date, request.end_date

        if request.period == "week":
            # 上一个完整自然周（周一至周日）
            this_monday = today - timedelta(days=today.weekday())
            start = this_monday - timedelta(days=7)
            return start, start + timedelta(days=6)

        # month：上一个完整自然月
        first_of_this_month = today.replace(day=1)
        last_month_end = first_of_this_month - timedelta(days=1)
        return last_month_end.replace(day=1), last_month_end

    # ── prompt 组装 ──
    def _build_user_prompt(self, period: str, start: date, end: date, data: ReportData) -> str:
        lines: list[str] = []
        label = "周报" if period == "week" else "月报" if period == "month" else "阶段报告"
        lines.append(f"请根据以下数据写一份{label}（{start.isoformat()} 至 {end.isoformat()}）。")
        lines.append("")

        lines.append(f"【日记】共 {len(data.diaries)} 篇")
        if data.diaries:
            for diary in data.diaries[:_MAX_DIARY_IN_PROMPT]:
                meta = " / ".join(
                    part for part in [diary.record_date, diary.weather, diary.mood] if part
                )
                title = diary.title or "（无标题）"
                lines.append(f"- {meta}｜{title}：{diary.summary or ''}")
            if len(data.diaries) > _MAX_DIARY_IN_PROMPT:
                lines.append(f"- …另有 {len(data.diaries) - _MAX_DIARY_IN_PROMPT} 篇未列出")
        else:
            lines.append("- 这段时间没有写日记")
        lines.append("")

        lines.append(f"【打卡】共 {len(data.checkins)} 个任务")
        if data.checkins:
            for stat in data.checkins:
                rate = int(round(stat.completion_rate * 100))
                lines.append(
                    f"- {stat.task_name or '未命名任务'}：{stat.completed_days}/{stat.total_days} 天（{rate}%）"
                )
        else:
            lines.append("- 这段时间没有打卡任务")
        lines.append("")

        lines.append(f"【未来 {_MEMORIAL_PREVIEW_DAYS} 天内的纪念日】共 {len(data.memorials)} 个")
        if data.memorials:
            for memorial in data.memorials:
                suffix = "今天" if memorial.days_until == 0 else f"还有 {memorial.days_until} 天"
                lines.append(f"- {memorial.title or '未命名纪念日'}：{memorial.memorial_date}（{suffix}）")
        else:
            lines.append("- 近期没有纪念日")
        lines.append("")

        lines.append("请严格按 system prompt 规定的 JSON 结构输出，不要任何额外文字。")
        return "\n".join(lines)

    # ── 解析 ──
    def _parse_output(
        self, reply: str, period: str, start: date, end: date, data: ReportData
    ) -> LifeReportResponse:
        payload = self._extract_json(reply)
        if payload is None:
            logger.warning("生活报告 JSON 解析失败，使用原文降级：%s", reply[:200])
            return self._fallback(period, start, end, data, None, raw_text=reply)

        highlights = payload.get("highlights")
        return LifeReportResponse(
            period=period,
            start_date=start.isoformat(),
            end_date=end.isoformat(),
            title=self._str(payload.get("title")) or self._default_title(period, start, end),
            summary=self._str(payload.get("summary")) or "",
            highlights=[self._str(item) for item in highlights if self._str(item)]
            if isinstance(highlights, list)
            else [],
            mood_trend=self._str(payload.get("moodTrend")),
            spending_insight=self._str(payload.get("spendingInsight")),
            checkin_insight=self._str(payload.get("checkinInsight")),
            next_advice=self._str(payload.get("nextAdvice")),
            diary_count=len(data.diaries),
            checkin_count=len(data.checkins),
            memorial_count=len(data.memorials),
        )

    @staticmethod
    def _extract_json(reply: str) -> dict[str, Any] | None:
        """容错提取：优先整体解析，失败则抓第一个 {...} 块（模型常包 ```json）。"""
        text = reply.strip()
        try:
            parsed = json.loads(text)
            return parsed if isinstance(parsed, dict) else None
        except json.JSONDecodeError:
            pass
        match = re.search(r"\{[\s\S]*\}", text)
        if not match:
            return None
        try:
            parsed = json.loads(match.group(0))
            return parsed if isinstance(parsed, dict) else None
        except json.JSONDecodeError:
            return None

    def _fallback(
        self,
        period: str,
        start: date,
        end: date,
        data: ReportData,
        error_message: str | None,
        raw_text: str | None = None,
    ) -> LifeReportResponse:
        """模型失败/解析失败时的降级：给出数据统计 + 原始文本（若有）。"""
        summary = raw_text.strip() if raw_text and raw_text.strip() else (
            f"这段时间你写了 {len(data.diaries)} 篇日记，"
            f"有 {len(data.checkins)} 个打卡任务在进行。"
            + (f"（AI 总结生成失败：{error_message}）" if error_message else "")
        )
        return LifeReportResponse(
            period=period,
            start_date=start.isoformat(),
            end_date=end.isoformat(),
            title=self._default_title(period, start, end),
            summary=summary[:_SUMMARY_MAX_LEN],
            highlights=[],
            diary_count=len(data.diaries),
            checkin_count=len(data.checkins),
            memorial_count=len(data.memorials),
        )

    @staticmethod
    def _default_title(period: str, start: date, end: date) -> str:
        if period == "week":
            return f"{start.month}月{start.day}日这周"
        if period == "month":
            return f"{start.year}年{start.month}月回顾"
        return f"{start.month}月{start.day}日 - {end.month}月{end.day}日"

    @staticmethod
    def _str(value: object) -> str | None:
        if isinstance(value, str) and value.strip():
            return value.strip()
        return None

    # ── 落库 ──
    def _insert_record(self, user_id: int, output: LifeReportResponse) -> str:
        from sqlalchemy import text

        from app.common.id_gen import next_id

        record_id = next_id()
        sql = text(
            "INSERT INTO biz_ai_life_report "
            "(id, account_id, period, start_date, end_date, title, summary, result_json, created_at) "
            "VALUES (:id, :uid, :period, :start_date, :end_date, :title, :summary, :result_json, :created_at)"
        )
        params = {
            "id": record_id,
            "uid": user_id,
            "period": output.period,
            "start_date": date.fromisoformat(output.start_date),
            "end_date": date.fromisoformat(output.end_date),
            "title": output.title[:255],
            "summary": (output.summary or "")[:_SUMMARY_MAX_LEN],
            "result_json": json.dumps(output.model_dump(by_alias=True, mode="json"), ensure_ascii=False),
            "created_at": datetime.now(),
        }
        with self._session_factory() as session, session.begin():
            session.execute(sql, params)
        return str(record_id)

    # ── 历史 ──
    def list_history(self, user_id: int, current: int, size: int) -> dict[str, Any]:
        from sqlalchemy import text

        offset = (current - 1) * size
        with self._session_factory() as session:
            rows = session.execute(
                text(
                    "SELECT id, period, start_date, end_date, title, summary, created_at "
                    "FROM biz_ai_life_report WHERE account_id = :uid "
                    "ORDER BY created_at DESC, id DESC LIMIT :size OFFSET :offset"
                ),
                {"uid": user_id, "size": size, "offset": offset},
            ).mappings().all()
            total = session.execute(
                text("SELECT COUNT(*) FROM biz_ai_life_report WHERE account_id = :uid"),
                {"uid": user_id},
            ).scalar_one()

        items = [
            LifeReportHistoryItem(
                id=str(row["id"]),
                period=row["period"],
                start_date=row["start_date"].isoformat() if row["start_date"] else "",
                end_date=row["end_date"].isoformat() if row["end_date"] else "",
                title=row["title"] or "",
                summary=row["summary"] or "",
                created_at=row["created_at"].isoformat() if row["created_at"] else None,
            ).model_dump(by_alias=True, mode="json")
            for row in rows
        ]
        return {"current": current, "size": size, "total": int(total), "list": items}

    def get_detail(self, user_id: int, record_id: int) -> LifeReportResponse:
        from sqlalchemy import text

        with self._session_factory() as session:
            row = session.execute(
                text(
                    "SELECT id, period, result_json, created_at FROM biz_ai_life_report "
                    "WHERE id = :id AND account_id = :uid"
                ),
                {"id": record_id, "uid": user_id},
            ).mappings().first()
        if row is None:
            raise BusinessException(ErrorCode.SYSTEM_ERROR, "报告不存在")
        payload = json.loads(row["result_json"]) if row["result_json"] else {}
        payload["id"] = str(row["id"])
        payload["createdAt"] = row["created_at"].isoformat() if row["created_at"] else None
        return LifeReportResponse.model_validate(payload)

    # ── 小工具 ──
    @staticmethod
    def _load_system_prompt() -> str:
        try:
            return _LIFE_REPORT_PROMPT_PATH.read_text(encoding="utf-8").strip()
        except FileNotFoundError:
            return _DEFAULT_SYSTEM_PROMPT


_service: LifeReportService | None = None


def get_life_report_service() -> LifeReportService:
    if _service is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "生活报告服务未初始化")
    return _service


def init_life_report_service(
    session_factory: Callable[[], Any],
    registry: AiProviderRegistry,
    gateway: AiGateway,
    report_client: ReportClient,
) -> LifeReportService:
    global _service
    _service = LifeReportService(session_factory, registry, gateway, report_client)
    return _service
