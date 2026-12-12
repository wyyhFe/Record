# apps/agent — AI 域服务

> Python 3.12 · FastAPI · SQLAlchemy · LangGraph · Redis · Milvus（可选）。聊天/润写/生活周报/RAG/Provider 管理/Agent 工具。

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
│   ├── ai/                        # AI 域（核心）
│   │   ├── router.py              # 路由注册（/agent/*）
│   │   ├── service.py             # 编排层：stream_chat / stream_rewrite（SSE 逐帧）
│   │   ├── gateway.py             # LLM 供应商 HTTP 客户端（anthropic/openai 两种 payload）
│   │   ├── provider_registry.py   # 供应商路由（is_default DESC 优先 + 用户绑定供应商）
│   │   ├── provider_service.py / provider_router.py / provider_schemas.py
│   │   │                          # Provider 管理（CRUD / AES-256-GCM 加密存储）
│   │   ├── admin_provider_router.py  # 管理端供应商配置接口
│   │   ├── conversation_store.py  # Redis 会话历史（含 reasoning 思考过程持久化）
│   │   ├── life_report_router.py / life_report_service.py / life_report_schemas.py
│   │   │                          # 生活周报/月报（跨模块聚合 + AI 生成）
│   │   ├── call_log.py            # 调用日志（scene 区分场景；雪花 id）
│   │   ├── crypto.py              # API Key AES-256-GCM（KEK=APP_AI_PROVIDER_KEK）
│   │   ├── report_client.py       # → Java internal 只读接口（INTERNAL_TOKEN）
│   │   ├── graph/                 # LangGraph 图（Agent 编排）
│   │   │   ├── state.py           # GraphState（TypedDict + add_messages reducer）
│   │   │   ├── nodes.py           # chatbot 节点 + ChatOpenAI 模型构造
│   │   │   ├── tools.py           # 工具注册表：draft_diary
│   │   │   └── builder.py         # StateGraph 组装 + 编译单例
│   │   ├── prompts/               # prompt 模板（system.md / rewrite/ / tag-suggest/）
│   │   ├── prompts_loader.py
│   │   └── schemas.py
│   ├── knowledge/                 # RAG 知识库（chunker / vector_store / service / router）
│   ├── common/                    # id_gen.py（雪花，对齐 Java ASSIGN_ID）、response.py
│   └── security/                  # jwt.py（APP_JWT_SECRET 与 Java 同一 HS256 自验签）
├── alembic/                       # ai_* / knowledge_* 表迁移
├── tests/                         # pytest 纯函数单测（无需 DB/Redis/Milvus）
└── pyproject.toml                 # uv 管理
```

## 主要接口

| 前缀                       | 内容                                                              |
| -------------------------- | ----------------------------------------------------------------- |
| `/agent/ai/chat/stream`    | 聊天 SSE（message / reasoning / tool_call / tool_result / error） |
| `/agent/ai/rewrite/stream` | 日记 AI 润写 SSE                                                  |
| `/agent/ai/conversations`  | 会话列表/新建/历史/重命名/删除                                    |
| `/agent/ai/life-report`    | 生活周报/月报生成、历史、详情                                     |
| `/agent/ai/tags/suggest`   | 标签 AI 推荐                                                      |
| `/agent/ai/providers`      | 供应商 CRUD / 默认 / 测试 / 拉模型                                |
| `/agent/knowledge/**`      | 知识库、文档、任务、检索、RAG 问答                                |

## 关键契约

- **SSE 帧协议**（前后端契约）：`message / reasoning / tool_call / tool_result / error`；`event:error` 帧 code 50011=未绑模型供应商。帧 data 必须单行 JSON，summary ≤ 60 字符。
- **域分割**：只写自己拥有的表（`ai_*` / `knowledge_*`）；业务数据一律走 `report_client` → Java internal 接口（只读）。
- **工具层**：工具即 LangGraph ToolNode 可调用的函数，统一返回 ToolResult；失败不抛异常穿透，收口 `ok=False`；userId 由后端注入，不由 LLM 生成；当前工具为 `draft_diary`（解析型，不直接写库）。
- **雪花 id**：无自增主键的表用 `app/common/id_gen.py` `next_id()`。

## 环境变量（apps/agent/.env，不入库）

`APP_JWT_SECRET`（与 Java 同值）、`APP_AI_PROVIDER_KEK`（换值会导致已存 API Key 无法解密）、`INTERNAL_TOKEN`、`MYSQL_HOST/PORT/USER/DATABASE`、`REDIS_HOST/PORT/PASSWORD/DB`、`CHAT_MAX_TOKENS=4096`。

## 细则

AI 编码代理工作方式见 [AGENTS.md](./AGENTS.md)；Agent 批次计划与契约见 [docs/specs/agent-integration-plan.md](../../docs/specs/agent-integration-plan.md)。
