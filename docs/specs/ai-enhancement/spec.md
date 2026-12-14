---
title: AI 能力完善 · 现状梳理与扩展规划
type: spec
status: Draft
owner: agent
created: 2026-12-13
updated: 2026-12-13
summary: agent 端 AI 链路全量梳理（聊天/供应商/会话/日志/RAG），识别 token 计量、模型与推理程度切换、检索增强等扩展点，给出分批落地口径与契约变更。
scope: [apps/agent, apps/web, apps/admin]
repos: [Record]
batch: TBD（按 tasks.md 分阶段建分支）
related: [tasks.md, ../agent-integration-plan.md]
---

# AI 能力完善 · 现状梳理与扩展规划

> 一句话：把 agent 现有 AI 链路梳理清楚，把"token 计量、模型/推理程度切换、检索增强"等扩展一次性规划到位，避免后续反复补丁式修改。

## 1. 现状链路（对齐代码，2026-12-13 取证）

### 1.1 请求全链路

```
apps/web (H5, 13000)
  │  fetch POST /agent/ai/chat/stream   （vite proxy /agent → 18100，compress:false）
  ▼
apps/agent (FastAPI, 18100, 前缀 /agent)
  ├─ deps.get_account_id          # JWT HS256 自验签（与 Java 同一把 APP_JWT_SECRET）
  ├─ ai/router.py                 # /ai/chat/stream、/ai/rewrite/stream、/ai/tags/suggest、会话 CRUD
  │    └─ _stream_with_resolve    # 解析期异常也转 SSE error 帧，保持流式契约
  ├─ ai/provider_registry.py      # 30s 进程内缓存；user rows 优先，system rows 兜底；DB 唯一事实源
  ├─ ai/service.py stream_chat
  │    ├─ conversation_store.load_chat_history   # Redis 取最近 20 条拼成字符串 prompt
  │    ├─ store.save_turn(user)
  │    ├─ graph_chat_enabled && 非 anthropic → ai/graph（LangGraph）
  │    │    └─ chatbot ⇄ tools（最多 6 轮）→ pending_tool_frames
  │    └─ 否则 → ai/gateway.py chat_stream（httpx 直连 SSE）
  ├─ ai/conversation_store.py     # Redis：messages list / summary string / index zset，TTL 7 天
  └─ ai/call_log.py               # MySQL biz_ai_call_log（雪花 id，失败不阻断）
  ▼
LLM 供应商（OpenAI 兼容 / Anthropic Messages，每请求按 provider 解析）
```

### 1.2 聊天请求参数（关键缺口）

| 参数         | 现状                                            | 问题                                  |
| ------------ | ----------------------------------------------- | ------------------------------------- |
| `providerId` | 后端支持；前端 `streamAiChat` **从未传**        | 用户无法按会话选供应商                |
| `model`      | 同上，后端支持、前端不传                        | 用户无法切换模型                      |
| temperature  | 全局 `settings.chat_temperature=0.2`            | 所有模型、所有场景一个值              |
| max_tokens   | 全局 `settings.chat_max_tokens=4096`            | 同上；模型级上限（models_json）被丢弃 |
| 推理程度     | **无**；`ReasoningAwareChatOpenAI` 只做回传展示 | 无法调节思考深度                      |
| usage        | **完全未采集**（见 §1.4）                       | 无 token 计量                         |

### 1.3 供应商模型元数据

- `biz_ai_provider.models_json` / `biz_ai_user_provider.models_json` 存 `[{id,name,contextWindow,maxTokens}]`。
- agent 侧 `AiModelSpec.parse()` 只取 `id/name/supports_chat/supports_embedding`，**contextWindow/maxTokens 被丢弃**；`AiModelSpecOut` DTO 有这两个字段，但从未被聊天链路使用。
- `ResolvedAiProvider.effective_chat_model()`：请求 model > 供应商默认 model > 报错。

### 1.4 Token 计量现状（缺口）

- gateway 直连路径：`_iter_sse_tokens` 只解析 `choices[0].delta` 的正文/推理增量，**忽略 `usage` 字段**；Anthropic 的 `message_delta.usage` 同样忽略。
- LangGraph 路径：`ChatOpenAI` 在**自定义 base_url** 下 `stream_usage` 默认关闭（已核实 langchain-openai 1.8.5 源码）；`AIMessageChunk.usage_metadata` 字段存在但拿不到值。
- `biz_ai_call_log` 无 token 列；会话消息、会话摘要也无 token 字段。
- 结论：**当前没有任何地方能回答"这个会话消耗了多少 token"**。

### 1.5 会话与记忆

- 仅 Redis，TTL 7 天，无 MySQL 落库 → 过期即丢，不可检索、不可导出。
- `load_chat_history` 把最近 `chat_max_messages=20` 条**拼成一段字符串**塞进 user prompt，不是结构化 messages → 工具消息、卡片不进上下文；长会话无摘要压缩，超上下文只能截断。
- `ConversationStore` 的 summary 里有 `knowledgeBaseId` 字段但**全链路未使用**（预留）。

### 1.6 RAG 现状

| 环节   | 实现                                                                      |
| ------ | ------------------------------------------------------------------------- |
| 切分   | `knowledge/chunker.py` 手写：字符滑窗 600 / 重叠 100 / 回扫 50 找句读边界 |
| 向量化 | `gateway.embed_all`：httpx 直连 OpenAI 兼容 `/embeddings`（无框架）       |
| 存储   | Milvus 2.4（pymilvus 直连，IVF_FLAT + COSINE，nlist=128）                 |
| 检索   | 多取 `top_k*4`（≤64）后**客户端过滤** user_id+kb_id，阈值 0.65            |
| 问答   | `ask_rag` 非流式；仅 admin 知识库 RAG 页可用                              |
| 与聊天 | **完全未接入**：聊天图里没有知识库检索工具，会话也未绑定知识库            |

### 1.7 代码中已发现的问题（本次一并登记，避免重复排查）

> 状态：2026-12-14 复核，`chore/agent-cleanup` 分支已处理第 2、4、5 条；第 1 条转 §9 重做；第 3 条随结构重排一并清理。

1. 「查日记工具」不存在：`graph/tools.py` 注册表**只有 `draft_diary`**，`query_bill_summary` 随记账功能下线被删。查日记/打卡/纪念日工具需按 `agent-integration-plan.md` §9 重做。
2. ~~`gateway.chat_vision`、`tools.sse_content_frame` 无任何调用方，是死代码。~~ 已处理：`sse_content_frame` 删除（连带单测）；`chat_vision` **保留**——它依赖的 `biz_ai_*.vision_model` 列、0003 迁移与 admin 录入 UI 都还在，属于「P1 待接活的能力预留」，不是历史包袱，删除会造成新的不一致。接活见 §2 P1「图片理解」。
3. 多个模块注释写「对齐 Java AiServiceImpl / AiGateway」，但 **Java 侧已无 AI 代码**（pom 无 AI 依赖、modules 无 ai/knowledge 目录）——注释过期，随结构重排清理。
4. ~~`config.rag_embedding_dimension` 未被使用（实际校验用 `milvus_dimension`）。~~ 已删除。
5. ~~`call_log` 的 `_SCENE_BILL_ANALYSIS` 常量无调用方（账单分析场景不存在）。~~ 已改名为 `_SCENE_LIFE_REPORT="LIFE_REPORT"`，对应函数 `save_life_report_call_log`；历史库里 `scene='BILL_ANALYSIS'` 的旧行保留不动。

## 2. 扩展需求（按优先级）

### P0 · Token 计量（会话消耗）

- 采集：两条路径都拿 usage（OpenAI 流式用 `stream_options.include_usage`；Anthropic 读 `message_start`/`message_delta` 的 usage；LangGraph 显式 `stream_usage=True`）。
- 下发：新增 SSE 帧 `usage`，携带 `{promptTokens, completionTokens, reasoningTokens?, totalTokens}`。
- 持久化：
  - `biz_ai_call_log` 加 4 列（prompt_tokens / completion_tokens / total_tokens / reasoning_tokens）。
  - Redis 消息体加 `usage`；会话摘要加 `totalTokens` 累计。
- 展示：H5 消息气泡下方显示本轮消耗；会话抽屉显示累计。

### P0 · 模型切换 + 推理程度

- 前端聊天请求携带 `providerId/model`（后端已支持，补前端）。
- `AiModelSpec.parse` 补读 `contextWindow/maxTokens`；模型级参数覆盖全局默认。
- 推理程度：`reasoning_effort`（OpenAI 兼容）→ ChatOpenAI 已支持（已核实 1.8.5 有该字段并写入 payload）；Anthropic 走 `thinking` 参数，**协议差异在 provider 层做映射**，不让前端感知。
- 模型元数据补 `supports_reasoning`（可选），用于前端是否显示推理程度选择器。
- 供应商设置页（admin + H5）的 models 编辑补 `contextWindow/maxTokens` 录入。

### P0 · 检索增强（RAG 进聊天）

- 新增只读工具 `search_knowledge`（进 graph 工具注册表）：复用 `KnowledgeService.search_chunks`，userId 后端注入。
- 会话绑定知识库：复用 summary 里已预留的 `knowledgeBaseId`；未绑定时工具不可见。
- 回答引用：复用 `search_chunks` 的 `relevanceScore`，新增 SSE 帧 `sources` 或在 done 帧附带引用列表；前端展示可折叠引用。
- 切分升级：字符 → token（`tiktoken` 已在 uv.lock 依赖树中，需确认直接依赖化）；**存量文档需重建索引**（chunk 表已有 `vector_id`，删除/重建路径要在工具里补齐）。
- 检索质量：客户端过滤改为 Milvus 原生 `expr` 过滤（或 pgvector 方案另议，见 §4 非目标）。

### P1 · 其他完善项（本次只登记，不排期）

| 项         | 说明                                                                         |
| ---------- | ---------------------------------------------------------------------------- |
| 上下文压缩 | 超 `chat_max_messages` 时用模型生成摘要，替代硬截断                          |
| 会话持久化 | Redis 7 天 TTL 之外落 MySQL（`biz_ai_conversation`/`message`），支持历史检索 |
| 结构化历史 | 聊天 prompt 从字符串拼接改为 messages 数组（含 tool 消息）                   |
| 模型降级链 | 供应商失败时按配置顺序回退（含超时/限流场景）                                |
| 用量统计页 | admin 侧按用户/场景/模型聚合 token 与耗时                                    |
| 成本估算   | 模型单价配置 → 按 usage 估算金额                                             |
| 图片理解   | 接活 `chat_vision` 死代码：上传图片 → 视觉模型 → 日记段落                    |
| 停止生成   | 前端已有 AbortController；后端需感知断连并落 call_log                        |
| 重试与幂等 | SSE 中途断开的重试口径（是否重发同一轮）                                     |
| 提示词版本 | `prompts/` 目录化 + 版本号，便于回滚                                         |
| 配额与限流 | 按用户/供应商的每分钟/每日调用与 token 上限                                  |
| 混合检索   | 向量 + 关键词（MySQL FULLTEXT/ngram）融合，再 rerank                         |

## 3. 契约变更（需同步到 agent-integration-plan.md §6.1）

1. **SSE 新帧 `usage`**：`data` 单行 JSON，`{promptTokens, completionTokens, reasoningTokens?, totalTokens}`；在 `done` 之前发一次。
2. **SSE 新帧 `sources`**：RAG 回答时在 `done` 前发，`{items: [{documentId, title, chunkIndex, score}]}`，≤10 条。
3. **请求体扩展**：`AiChatRequest` 增 `reasoningEffort`（可选，`low|medium|high`）、`knowledgeBaseId`（可选）。
4. **DB**：`biz_ai_call_log` 加 4 个 token 列（alembic 0004，幂等 `information_schema` 检查，策略同 0003）；V1 基线同步补列（新库）。

## 4. 非目标

- **不迁 PostgreSQL / pgvector**：Java 主库锁 MySQL、Milvus 已独立运维；收益（少一个中间件）不足以覆盖主库重写成本。除非将来要做"MySQL+Milvus 合一"的架构级决策。
- **不引入 LangChain 的向量模块 / text splitter**：现有 `chunker.py` 与 `vector_store.py` 是显式代码，可控、可观测；引入框架反而增加版本耦合。
- **不在本批做 A2A / 多 Agent**：归 agent-integration-plan 的 Batch 5/6。
- **不改 Java**：AI 域全部在 agent；跨域数据只走 `report_client` 只读。

## 5. 风险

| 风险                                             | 对策                                                                 |
| ------------------------------------------------ | -------------------------------------------------------------------- |
| usage 字段各供应商支持度不一（部分兼容端不返回） | 拿不到时写 0 并标记 `usageEstimated=false`，前端不显示或显示"未统计" |
| reasoning_effort 非标准字段，部分兼容端会 400    | 按 provider 配置开关（`supports_reasoning`），默认不传               |
| RAG 接入后聊天延迟上升                           | 工具调用异步化 + 检索结果缓存；`top_k`/阈值可配                      |
| 切分改 token 后存量向量失效                      | 迁移脚本：遍历文档重建 chunk + 向量（任务表已有 REINDEX 类型）       |
| 会话历史字符串拼接改动影响多轮行为               | 先补单测锁定现有行为，再替换                                         |

## 6. 验收标准

- [ ] 聊天结束后 `usage` 帧到达前端，消息气泡与会话摘要显示 token 数；`biz_ai_call_log` 有 token 列数据。
- [ ] 聊天页可选择供应商/模型与推理程度，选择随请求生效并可在会话中切换。
- [ ] 绑定知识库的会话可回答"根据我的笔记…"，回答附带可展开的引用来源。
- [ ] 存量文档可重建索引（token 切分），重建前后检索结果有对照记录。
- [ ] 上述契约节更新到 `agent-integration-plan.md`，旧前端不认识新帧仍可正常聊天。

## 7. 追溯

- 现状取证：2026-12-13，基于 `refactor/personal-archive` 分支代码。
- 执行清单见 [tasks.md](./tasks.md)。
