# apps/agent — AI 域服务

> Python 3.12 · FastAPI · SQLAlchemy · LangGraph · Redis · Milvus（可选）。聊天/生活周报/RAG/系统供应商管理/Agent 工具。

## 快速开始

```bash
uv sync --dev
uv run uvicorn app.main:app --reload --port 18100   # 前缀 /agent
uv run ruff check . && uv run mypy app && uv run pytest   # CI 同款三连
```

健康检查：`http://localhost:18100/agent/health`
web 的 vite proxy 把 `/agent` 反代到 18100（`compress:false`，防 SSE 缓冲）。

## 目录结构

```
apps/agent/
├── app/
│   ├── main.py
│   ├── core/                      # 公共底座
│   │   ├── config.py / db.py / deps.py
│   │   ├── common/                # id_gen.py（雪花）、response.py
│   │   └── security/              # jwt.py
│   ├── ai/                        # AI 域
│   │   ├── router.py / schemas.py / service.py   # 聊天 SSE + 会话 CRUD
│   │   ├── chat/                  # conversation_store.py / call_log.py / prompts_loader.py / prompts/
│   │   ├── providers/             # registry.py / service.py / schemas.py / crypto.py
│   │   │                          # model_factory.py（ChatOpenAI/ChatAnthropic 统一工厂）/ admin_router.py
│   │   ├── graph/                 # state.py / nodes.py / tools.py / builder.py（LangGraph 编排）
│   │   └── life_report/           # router.py / schemas.py / service.py / report_client.py
│   └── knowledge/                 # RAG 知识库（chunker / vector_store / service / router）
├── alembic/                       # ai_* / knowledge_* 表迁移
├── tests/                         # pytest 纯函数单测（无需 DB/Redis/Milvus）
└── pyproject.toml                 # uv 管理
```

## 主要接口

| 前缀                        | 内容                                                                        |
| --------------------------- | --------------------------------------------------------------------------- |
| `/agent/ai/chat/stream`     | 聊天 SSE（message / reasoning / tool_call / tool_result / ai_card / error） |
| `/agent/ai/conversations`   | 会话列表/新建/历史/重命名/删除                                              |
| `/agent/ai/life-report`     | 生活周报/月报生成、历史、详情                                               |
| `/agent/ai/tags/suggest`    | 标签 AI 推荐                                                                |
| `/agent/ai/admin/providers` | 系统内置供应商 CRUD / 默认 / 测试 / 拉模型（admin）                         |
| `/agent/knowledge/**`       | 知识库、文档、任务、检索、RAG 问答                                          |

## 关键契约

- **SSE 帧协议**（前后端契约）：`message / reasoning / tool_call / tool_result / ai_card / error`；`event:error` 帧 code 50011=未绑模型供应商。帧 data 必须单行 JSON，summary ≤ 60 字符。
- **域分割**：只写自己拥有的表（`ai_*` / `knowledge_*`）；业务数据一律走 `report_client` → Java internal 接口（只读）。
- **工具层**：统一返回 ToolResult；失败不抛异常穿透，收口 `ok=False`；userId 由后端注入；当前工具：`draft_diary`（解析型）、`query_diaries` / `query_checkins` / `query_memorials`（只读）。
- **模型调用**：OpenAI 兼容与 Anthropic 统一走 LangChain `ChatOpenAI` / `ChatAnthropic`（`providers/model_factory.py`）。
- **雪花 id**：无自增主键的表用 `app/core/common/id_gen.py` `next_id()`。

## 环境变量（apps/agent/.env，不入库）

`APP_JWT_SECRET`（与 Java 同值）、`APP_AI_PROVIDER_KEK`（换值会导致已存 API Key 无法解密）、`INTERNAL_TOKEN`、`MYSQL_HOST/PORT/USER/DATABASE`、`REDIS_HOST/PORT/PASSWORD/DB`、`CHAT_MAX_TOKENS=4096`。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)；Agent 待办见 [todos/agent/TODO.md](../../todos/agent/TODO.md)，批次计划与契约见 [todos/agent/agent-integration-plan.md](../../todos/agent/agent-integration-plan.md)。
