# apps/agent/AGENTS.md — AI 域服务（AI 代理细则）

> 通用规则、红线、命令速查在根 [AGENTS.md](../../AGENTS.md)；Agent 批次计划与接口契约在 [docs/specs/agent-integration-plan.md](../../docs/specs/agent-integration-plan.md)。本文件只放 agent 特有的内容。

## 改代码前

- **域分割**：只写 `ai_*` / `knowledge_*` 表（alembic 迁移）；业务数据走 `ledger_client` → Java internal（只读）。禁止直连业务表。
- **SSE 帧协议是契约**：`message / reasoning / tool_call / tool_result / error`，data 单行 JSON、summary ≤ 60 字符；改协议先改 specs 契约节，再动 `service.py`/前端。
- **工具层（graph/tools.py）**：统一返回 ToolResult；失败收口 `ok=False` 不抛穿透；userId 后端注入；写操作两段式（agent 只解析，前端确认后走普通 REST）。
- **雪花 id**：无自增主键的表（`biz_ai_call_log`、`biz_ai_bill_analysis_record`）INSERT 必须带 `id_gen.next_id()`，对齐 Java ASSIGN_ID（_EPOCH=1288834974657）。
- **供应商路由**：系统供应商查询必须 `ORDER BY is_default DESC, id ASC`；API Key 加解密走 `crypto.py`（KEK=`APP_AI_PROVIDER_KEK`，换值=已存 Key 全废）。
- **会话历史**：`conversation_store.py` save_turn 存 message+reasoning；memory 记忆不含 reasoning（防污染上下文）。

## 已知坑

- 供应商吐流节奏（如 sensenova）可能爆发式非逐 token——链路自身零缓冲已验证，这不是 bug。
- gateway 请求头带 `Accept-Encoding: identity` 防 gzip SSE 缓冲，别删。
- 调用日志 `call_log.py`：列名是 `account_id`（不是 user_id），主键 id 手动雪花。
- vite proxy `/agent` 必须 `compress:false`（改前端时注意）。

## 验证

```bash
uv run ruff check . && uv run mypy app && uv run pytest   # CI 同款三连
uv run python -m py_compile app/ai/xxx.py                 # 单文件快速语法检查
```

本地联调：Redis/MySQL 走隧道或直连服务器库（compose 已对外放开 3306/6379）；重启 agent 才生效（uvicorn --reload 只对文件改动生效，env 改动要重启）。
