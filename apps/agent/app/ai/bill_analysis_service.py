"""账单分析服务 —— 对齐已删除的 Java AiServiceImpl.analyzeBills，逐段还原算法。

链路：Java 内部只读接口拉账单 → Python 聚合分类/样本 → 调模型出 JSON →
解析（失败降级 fallback）→ 写 biz_ai_bill_analysis_record 历史 + biz_ai_call_log。
账单数据归 Java，agent 只读（经 ledger_client）；AI 结论归 agent（写 ai 域表）。
"""

from __future__ import annotations

import calendar
import json
import logging
import time
from collections import OrderedDict
from collections.abc import Callable
from datetime import date, datetime
from decimal import ROUND_HALF_UP, Decimal
from typing import Any

from app.ai import call_log
from app.ai.bill_analysis_schemas import (
    AiAnalysisOutput,
    BillAnalysisHistoryVO,
    BillAnalysisRequest,
    BillAnalysisResponse,
    CategoryAmountVO,
    EntrySampleVO,
)
from app.ai.gateway import AiGateway
from app.ai.ledger_client import LedgerClient, LedgerEntry
from app.ai.prompts_loader import PROMPTS_DIR
from app.ai.provider_registry import AiProviderRegistry, ResolvedAiProvider
from app.common.response import BusinessException, ErrorCode
from app.config import settings

logger = logging.getLogger("record.ai.bill")

_CATEGORY_UNCATEGORIZED = "未分类"
_BILL_SYSTEM_PROMPT_PATH = PROMPTS_DIR / "bill-analysis" / "system.md"
_DEFAULT_BILL_SYSTEM_PROMPT = "你是专业的个人账单分析助手。"


def _q2(value: Decimal | float | int) -> Decimal:
    """金额统一 2 位小数 HALF_UP（对齐 Java setScale(2, HALF_UP)）。"""
    return Decimal(str(value)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)


def _ratio4(amount: Decimal, total: Decimal) -> Decimal:
    """占比 4 位小数 HALF_UP；total=0 时返回 0（避免除零）。"""
    if total == 0:
        return Decimal("0")
    return (amount / total).quantize(Decimal("0.0001"), rounding=ROUND_HALF_UP)


class BillAnalysisService:
    def __init__(
        self,
        session_factory: Callable[[], Any],
        registry: AiProviderRegistry,
        gateway: AiGateway,
        ledger_client: LedgerClient,
    ) -> None:
        self._session_factory = session_factory
        self._registry = registry
        self._gateway = gateway
        self._ledger = ledger_client

    # ── 主入口 ──
    def analyze(self, user_id: int, request: BillAnalysisRequest) -> BillAnalysisResponse:
        start_time = time.monotonic()
        end_date, start_date = self._resolve_window(request)
        safe_limit = self._resolve_limit(request.limit)
        book_id = request.book_id
        question = request.question.strip() if request.question and request.question.strip() else None

        book_name: str | None = None
        if book_id is not None:
            book = self._ledger.find_book(user_id, book_id)
            book_name = book.name

        entries = self._ledger.range_entries(user_id, book_id, start_date, end_date, safe_limit)
        total_income, total_expense, expense_by_cat, income_by_cat = self._aggregate(entries)
        balance = total_income - total_expense

        expense_categories = self._build_category_list(expense_by_cat, total_expense)
        income_categories = self._build_category_list(income_by_cat, total_income)
        samples = self._build_samples(entries, book_name)

        # 调模型出 JSON；任何失败降级为 fallback 文案（不抛给前端），与 Java 口径一致
        error_message: str | None = None
        provider: ResolvedAiProvider | None = None
        model: str | None = None
        try:
            provider = self._registry.resolve_chat_provider(user_id, request.provider_id)
            model = self._gateway.require_chat_model(provider, request.model)
            output = self._invoke_model(
                provider, request.model, start_date, end_date, book_name,
                len(entries), total_income, total_expense, balance,
                expense_categories, income_categories, samples, question,
            )
        except BusinessException as exc:
            error_message = exc.message
            output = AiAnalysisOutput.fallback("AI 分析失败：" + (error_message or "未知错误"))
        except Exception as exc:  # noqa: BLE001 - 降级不抛
            error_message = str(exc) or exc.__class__.__name__
            output = AiAnalysisOutput.fallback("AI 分析失败：" + (error_message or "未知错误"))

        # 完整分析响应（先构造，落库 + 返回复用同一份）
        response = BillAnalysisResponse(
            start_date=start_date,
            end_date=end_date,
            book_id=book_id,
            book_name=book_name,
            entry_count=len(entries),
            total_income=float(_q2(total_income)),
            total_expense=float(_q2(total_expense)),
            balance=float(_q2(balance)),
            expense_categories=expense_categories,
            income_categories=income_categories,
            samples=samples,
            summary=output.summary,
            observations=output.observations,
            risks=output.risks,
            suggestions=output.suggestions,
        )

        # 写历史记录（失败忽略）；result_json 存完整结果供详情页还原
        summary = self._truncate(output.summary, settings.bill_analysis_summary_max_length)
        try:
            self._insert_record(
                user_id=user_id, book_id=book_id, book_name=book_name,
                start_date=start_date, end_date=end_date, entry_count=len(entries),
                question=question, summary=summary, result=response,
            )
        except Exception:  # noqa: BLE001
            logger.exception("写入账单分析历史失败")

        # 写调用日志（scene=BILL_ANALYSIS）
        call_log.save_bill_analysis_call_log(
            self._session_factory,
            user_id=user_id,
            provider_tag=self._gateway.provider_tag(provider) if provider else None,
            model=model,
            success=error_message is None,
            duration_ms=int((time.monotonic() - start_time) * 1000),
            error_message=call_log.short_error_message(error_message),
        )

        return response

    # ── 窗口/limit 解析 ──
    def _resolve_window(self, request: BillAnalysisRequest) -> tuple[date, date]:
        """year+month 优先（修复前端月份选择器），其次 startDate/endDate，最后默认最近 N 天。"""
        if request.year and request.month:
            year, month = request.year, request.month
            start = date(year, month, 1)
            end = date(year, month, calendar.monthrange(year, month)[1])
            return end, start
        if request.end_date or request.start_date:
            end = request.end_date or date.today()
            start = request.start_date or end.fromordinal(
                max(end.toordinal() - max(settings.bill_analysis_default_days, 1) + 1, 1)
            )
            if start > end:
                raise BusinessException(ErrorCode.SYSTEM_ERROR, "开始日期不能晚于结束日期")
            return end, start
        end = date.today()
        start = end.fromordinal(
            max(end.toordinal() - max(settings.bill_analysis_default_days, 1) + 1, 1)
        )
        return end, start

    def _resolve_limit(self, requested: int | None) -> int:
        """钳制到 [1, max_entries]；null/非正 → max_entries（控制 prompt 大小）。"""
        max_entries = max(settings.bill_analysis_max_entries, 1)
        if requested is None or requested <= 0:
            return max_entries
        return min(requested, max_entries)

    # ── 聚合 ──
    def _aggregate(
        self, entries: list[LedgerEntry]
    ) -> tuple[Decimal, Decimal, OrderedDict[str, Decimal], OrderedDict[str, Decimal]]:
        """按收支 + 分类聚合金额。保持插入顺序（LinkedHashMap 语义）。"""
        total_income = Decimal("0")
        total_expense = Decimal("0")
        income_by_cat: OrderedDict[str, Decimal] = OrderedDict()
        expense_by_cat: OrderedDict[str, Decimal] = OrderedDict()
        for entry in entries:
            amount = Decimal(str(entry.amount or 0))
            categories = entry.tags if entry.tags else [_CATEGORY_UNCATEGORIZED]
            if entry.type == "INCOME":
                total_income += amount
                for cat in categories:
                    income_by_cat[cat] = income_by_cat.get(cat, Decimal("0")) + amount
            elif entry.type == "EXPENSE":
                total_expense += amount
                for cat in categories:
                    expense_by_cat[cat] = expense_by_cat.get(cat, Decimal("0")) + amount
        return total_income, total_expense, expense_by_cat, income_by_cat

    def _build_category_list(
        self, by_cat: OrderedDict[str, Decimal], total: Decimal
    ) -> list[CategoryAmountVO]:
        if not by_cat:
            return []
        items = [
            CategoryAmountVO(
                name=name,
                amount=float(_q2(amount)),
                ratio=float(_ratio4(amount, total)),
            )
            for name, amount in by_cat.items()
        ]
        items.sort(key=lambda item: item.amount, reverse=True)
        return items

    def _build_samples(self, entries: list[LedgerEntry], default_book_name: str | None) -> list[EntrySampleVO]:
        ranked = sorted(
            entries,
            key=lambda entry: entry.amount or 0.0,
            reverse=True,
        )[: settings.bill_analysis_sample_limit]
        return [
            EntrySampleVO(
                entry_date=_parse_date(entry.entry_date),
                type=entry.type,
                amount=float(_q2(entry.amount or 0)),
                book_name=default_book_name,
                category="/".join(entry.tags) if entry.tags else _CATEGORY_UNCATEGORIZED,
                remark=entry.remark,
            )
            for entry in ranked
        ]

    # ── 模型调用 + 解析 ──
    def _invoke_model(
        self,
        provider: ResolvedAiProvider,
        requested_model: str | None,
        start_date: date,
        end_date: date,
        book_name: str | None,
        entry_count: int,
        total_income: Decimal,
        total_expense: Decimal,
        balance: Decimal,
        expense_categories: list[CategoryAmountVO],
        income_categories: list[CategoryAmountVO],
        samples: list[EntrySampleVO],
        question: str | None,
    ) -> AiAnalysisOutput:
        system_prompt = self._load_system_prompt()
        user_prompt = self._build_prompt(
            start_date, end_date, book_name, entry_count, total_income, total_expense,
            balance, expense_categories, income_categories, samples, question,
        )
        model = self._gateway.require_chat_model(provider, requested_model)
        reply = self._gateway.chat_text(provider, requested_model, system_prompt, user_prompt)
        output = self._parse_analysis_json(reply, provider, model)
        if output.provider is None:
            # 解析降级场景补上 provider/model，便于 call_log 定位
            return AiAnalysisOutput(
                provider.describe(), output.model or model,
                output.summary, output.observations, output.risks, output.suggestions,
            )
        return output

    def _build_prompt(
        self,
        start_date: date,
        end_date: date,
        book_name: str | None,
        entry_count: int,
        total_income: Decimal,
        total_expense: Decimal,
        balance: Decimal,
        expense_categories: list[CategoryAmountVO],
        income_categories: list[CategoryAmountVO],
        samples: list[EntrySampleVO],
        question: str | None,
    ) -> str:
        parts: list[str] = []
        parts.append("以下是用户账单的结构化概览，请基于这些数据生成 JSON 格式的分析。\n\n")
        parts.append(f"【时间范围】{start_date} 至 {end_date}\n")
        parts.append(f"【账本】{book_name if book_name else '全部账本'}\n")
        parts.append(f"【账单条数】{entry_count}\n")
        parts.append(f"【总收入】{self._fmt(total_income)}\n")
        parts.append(f"【总支出】{self._fmt(total_expense)}\n")
        parts.append(f"【结余】{self._fmt(balance)}\n\n")
        parts.append("【支出分类占比】\n")
        parts.append(self._category_lines(expense_categories))
        parts.append("\n")
        parts.append("【收入分类占比】\n")
        parts.append(self._category_lines(income_categories))
        parts.append("\n")
        parts.append("【高金额样本】\n")
        if not samples:
            parts.append("- 无\n")
        else:
            for sample in samples:
                parts.append(
                    f"- {sample.entry_date} {sample.type} {self._fmt(Decimal(str(sample.amount)))} "
                    f"分类={sample.category or '无'} 备注={sample.remark or '无'}\n"
                )
        if question:
            parts.append(f"\n【用户补充问题】{question}\n")
        parts.append("\n请严格按 system 中描述的 JSON 结构输出，不要输出多余文字。")
        return "".join(parts)

    @staticmethod
    def _category_lines(items: list[CategoryAmountVO]) -> str:
        if not items:
            return "- 无\n"
        lines: list[str] = []
        for item in items:
            ratio_percent = (Decimal(str(item.ratio)) * 100).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
            lines.append(
                f"- {item.name} 金额={_q2(Decimal(str(item.amount)))} 占比={ratio_percent}%\n"
            )
        return "".join(lines)

    def _parse_analysis_json(
        self, reply: str, provider: ResolvedAiProvider, model: str
    ) -> AiAnalysisOutput:
        if not reply or not reply.strip():
            return AiAnalysisOutput.fallback("AI 没有返回内容")
        trimmed = reply.strip()
        begin = trimmed.find("{")
        end = trimmed.rfind("}")
        if begin < 0 or end <= begin:
            return AiAnalysisOutput.fallback(trimmed)
        json_str = trimmed[begin : end + 1]
        try:
            node = json.loads(json_str)
        except (json.JSONDecodeError, ValueError):
            return AiAnalysisOutput.fallback(trimmed)
        if not isinstance(node, dict):
            return AiAnalysisOutput.fallback(trimmed)
        summary = self._text_or_empty(node.get("summary"))
        observations = self._read_string_array(node.get("observations"))
        risks = self._read_string_array(node.get("risks"))
        suggestions = self._read_string_array(node.get("suggestions"))
        if not summary:
            summary = trimmed
        return AiAnalysisOutput(provider.describe(), model, summary, observations, risks, suggestions)

    @staticmethod
    def _read_string_array(node: Any) -> list[str]:
        if not isinstance(node, list):
            return []
        result: list[str] = []
        for item in node:
            value = item if isinstance(item, str) else json.dumps(item, ensure_ascii=False)
            if value.strip():
                result.append(value.strip())
        return result

    @staticmethod
    def _text_or_empty(node: Any) -> str:
        if node is None:
            return ""
        return node if isinstance(node, str) else json.dumps(node, ensure_ascii=False)

    # ── 历史记录 ──
    def list_history(self, user_id: int, current: int, size: int) -> dict[str, Any]:
        """倒序分页查 biz_ai_bill_analysis_record，映射 BillAnalysisHistoryVO。"""
        from sqlalchemy import text

        page = max(current, 1)
        page_size = min(max(size, 1), 100)
        offset = (page - 1) * page_size
        with self._session_factory() as session:
            rows = session.execute(
                text(
                    "SELECT id, created_at, start_date, end_date, book_id, book_name, "
                    "entry_count, summary, question FROM biz_ai_bill_analysis_record "
                    "WHERE account_id = :uid ORDER BY created_at DESC, id DESC "
                    "LIMIT :limit OFFSET :offset"
                ),
                {"uid": user_id, "limit": page_size, "offset": offset},
            ).mappings().all()
            total = session.execute(
                text("SELECT COUNT(*) FROM biz_ai_bill_analysis_record WHERE account_id = :uid"),
                {"uid": user_id},
            ).scalar()
        items = [self._to_history_vo(dict(row)) for row in rows]
        return {
            "current": page,
            "size": page_size,
            "total": int(total or 0),
            "list": [item.model_dump(by_alias=True, mode="json") for item in items],
        }

    def get_history_detail(self, user_id: int, record_id: str) -> BillAnalysisResponse:
        """按 id 取单条历史详情：result_json 还原完整 BillAnalysisResponse。"""
        from sqlalchemy import text

        with self._session_factory() as session:
            row = session.execute(
                text(
                    "SELECT id, created_at, start_date, end_date, book_id, book_name, "
                    "entry_count, summary, question, result_json "
                    "FROM biz_ai_bill_analysis_record "
                    "WHERE account_id = :uid AND id = :rid"
                ),
                {"uid": user_id, "rid": record_id},
            ).mappings().first()
        if row is None:
            raise BusinessException(ErrorCode.NOT_FOUND, "分析记录不存在")
        data = row.get("result_json")
        created = _parse_datetime(row.get("created_at"))
        if not (isinstance(data, str) and data.strip()):
            raise BusinessException(ErrorCode.NOT_FOUND, "分析详情数据不存在")
        try:
            result = BillAnalysisResponse.model_validate_json(data)
        except (ValueError, TypeError) as e:
            logger.error("解析 result_json 失败，record_id=%s", record_id, exc_info=e)
            raise BusinessException(
                ErrorCode.NOT_FOUND, "分析详情数据异常"
            ) from e
        result.created_at = created or result.created_at
        return result

    @staticmethod
    def _to_history_vo(row: dict[str, Any]) -> BillAnalysisHistoryVO:
        created = row.get("created_at")
        if isinstance(created, str):
            try:
                created = datetime.fromisoformat(created)
            except ValueError:
                created = None
        start = _parse_date(row.get("start_date"))
        end = _parse_date(row.get("end_date"))
        return BillAnalysisHistoryVO(
            id=str(row["id"]) if row.get("id") is not None else None,
            created_at=created,
            start_date=start,
            end_date=end,
            book_id=row.get("book_id"),
            book_name=row.get("book_name"),
            entry_count=row.get("entry_count") or 0,
            summary=row.get("summary") or "",
            question=row.get("question"),
        )

    def _insert_record(
        self,
        *,
        user_id: int,
        book_id: int | None,
        book_name: str | None,
        start_date: date,
        end_date: date,
        entry_count: int,
        question: str | None,
        summary: str,
        result: BillAnalysisResponse,
    ) -> None:
        from sqlalchemy import text

        from app.common.id_gen import next_id

        sql = text(
            "INSERT INTO biz_ai_bill_analysis_record "
            "(id, account_id, book_id, book_name, start_date, end_date, entry_count, question, "
            "summary, result_json, created_at) "
            "VALUES (:id, :uid, :book_id, :book_name, :start_date, :end_date, :entry_count, "
            ":question, :summary, :result_json, :created_at)"
        )
        # 完整结果 camelCase JSON 落库，供详情页还原（分类占比/建议/风险等）
        result_json = json.dumps(
            result.model_dump(by_alias=True, mode="json"),
            ensure_ascii=False,
        )
        params: dict[str, Any] = {
            "id": next_id(),
            "uid": user_id,
            "book_id": book_id,
            "book_name": book_name,
            "start_date": start_date,
            "end_date": end_date,
            "entry_count": entry_count,
            "question": question,
            "summary": summary,
            "result_json": result_json,
            "created_at": datetime.now(),
        }
        with self._session_factory() as session, session.begin():
            session.execute(sql, params)

    # ── 小工具 ──
    @staticmethod
    def _load_system_prompt() -> str:
        try:
            return _BILL_SYSTEM_PROMPT_PATH.read_text(encoding="utf-8").strip()
        except FileNotFoundError:
            return _DEFAULT_BILL_SYSTEM_PROMPT

    @staticmethod
    def _fmt(value: Decimal) -> str:
        return f"{_q2(value)}"

    @staticmethod
    def _truncate(value: str, max_len: int) -> str:
        if not value:
            return ""
        return value[:max_len]


def _parse_date(value: Any) -> date | None:
    if value is None:
        return None
    if isinstance(value, date):
        return value
    if isinstance(value, str):
        try:
            return date.fromisoformat(value)
        except ValueError:
            return None
    return None


def _parse_datetime(value: Any) -> datetime | None:
    if value is None:
        return None
    if isinstance(value, datetime):
        return value
    if isinstance(value, str):
        try:
            return datetime.fromisoformat(value)
        except ValueError:
            return None
    return None


_service: BillAnalysisService | None = None


def get_bill_analysis_service() -> BillAnalysisService:
    if _service is None:
        raise BusinessException(ErrorCode.SYSTEM_ERROR, "账单分析服务未初始化")
    return _service


def init_bill_analysis_service(
    session_factory: Callable[[], Any],
    registry: AiProviderRegistry,
    gateway: AiGateway,
    ledger_client: LedgerClient,
) -> BillAnalysisService:
    global _service
    _service = BillAnalysisService(session_factory, registry, gateway, ledger_client)
    return _service
