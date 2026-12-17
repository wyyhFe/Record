# Agent 端待办（apps/agent）

> 方案与契约：
>
> - AI Agent 接入规划（LangGraph → A2A、SSE 帧契约、工具契约、批次进度）：[agent-integration-plan.md](./agent-integration-plan.md)
> - AI 能力完善方案：[docs/specs/ai-enhancement/spec.md](../../docs/specs/ai-enhancement/spec.md)
> - 文章模块方案：[docs/specs/article-module/spec.md](../../docs/specs/article-module/spec.md)

## 一、Agent 接入规划（未完成批次）

详细范围见 [agent-integration-plan.md](./agent-integration-plan.md) §5 / §8。

- [ ] **Batch 4 — 会话状态升级**：新增 `graph/checkpointer.py`（RedisSaver，复用现有 Redis 配置）；历史接口兼容 `GET /ai/conversations/{id}/messages`；#5 综合问答（跨模块聚合工具）。验收：跨轮指代正确，会话切换/重命名/删除不回归
- [ ] **Batch 5 — A2A Server**：`a2a-sdk` 依赖（实施时核对最新版本/协议字段）；新增 `app/a2a/`（AgentCard 技能：diary_draft / chat，JSON-RPC over HTTP+SSE 端点）
- [ ] **Batch 6 — 多 Agent + 主动式**：supervisor 编排（#23）、定时简报（#19）、其余场景按优先级拆小批

## 二、AI 能力完善（方案见 ai-enhancement/spec.md）

阶段 0（闸门）→ 1 → 2 → 3 → 4；阶段 5 为登记项，不排期。

### 阶段 0 · spike（闸门，先行）

- [ ] 用 curl 实测 sensenova / DeepSeek 的 OpenAI 兼容端点：流式请求带 `stream_options.include_usage=true` 是否返回 usage；不返回时是否报错
- [ ] 实测 Anthropic 协议供应商流式响应里 `message_start` / `message_delta` 的 usage 结构
- [ ] 实测 `reasoning_effort` 在各供应商的接受度（400 / 忽略 / 生效）
- [ ] 实测 `reasoning_content` 与 `reasoning_effort` 组合下的行为（思考型模型）
- [ ] **决策产出：每个供应商「usage 可采集 / reasoning_effort 可用」矩阵，写回 spec.md §5 风险表**

> 若某供应商不支持 usage：该供应商路径写 0 + `usageEstimated=false`，不阻断后续阶段。

### 阶段 1 · Token 计量（`fix/ai-usage`）

- [ ] `app/ai/providers/model_factory.py` 流式链路采集 usage（OpenAI `choices[].usage` / 顶层 `usage`；Anthropic `message_start.message.usage` + `message_delta.usage`），产出 `("usage", json)` 帧；流式请求补 `stream_options.include_usage=true`（按供应商能力开关）
- [ ] `app/ai/graph/nodes.py`：`build_chat_model` / `create_chat_model` 显式传 `stream_usage=True`（自定义 base_url 下默认关闭）
- [ ] `app/ai/service.py`：`stream_chat` 收集 usage，在 `done` 前发 `usage` 帧；空回复/异常路径也尽量落日志
- [ ] `app/ai/chat/call_log.py`：`_insert` 增 prompt/completion/total/reasoning token 参数
- [ ] `alembic/versions/0006_ai_usage_tokens.py`：`biz_ai_call_log` 加 4 列（`information_schema` 幂等检查）
- [ ] `app/ai/chat/conversation_store.py`：消息体加 `usage`；summary 加 `totalTokens` 累计
- [ ] `app/ai/schemas.py`：`AiChatRequest` 增可选 `reasoningEffort`、`knowledgeBaseId`

### 阶段 2 · 模型切换 + 推理程度（`fix/ai-model-switch`）

- [ ] `app/ai/providers/registry.py`：`AiModelSpec.parse` 补读 `context_window` / `max_tokens` / `supports_reasoning`；`ResolvedAiProvider` 增 `model_spec(requested_model)` 查询方法
- [ ] `app/ai/providers/model_factory.py`：max_tokens 取「请求模型 spec > 全局默认」；`reasoning_effort` 仅当 provider 声明支持时写入
- [ ] `app/ai/graph/nodes.py`：模型构造同上取模型级参数与 reasoning_effort
- [ ] `app/ai/router.py` + `service.py`：`stream_chat` 透传 `providerId/model/reasoningEffort`
- [ ] `app/ai/schemas.py`：`AiProviderSaveRequest` 的 models 项已含 contextWindow/maxTokens，确认 VO 回显

### 阶段 3 · RAG 进聊天（`fix/ai-rag-chat`）

- [ ] `app/ai/graph/tools.py`：新增只读工具 `search_knowledge`（参数 `{query, topK?}`），内部调 `KnowledgeService.search_chunks`；userId 由 `run_tool` 注入
- [ ] 工具可见性：`function_schemas()` 按会话绑定的 `knowledgeBaseId` 动态过滤（无绑定不暴露该工具）
- [ ] `app/ai/graph/nodes.py`：工具出参进 ToolMessage；回答引用由 `service.stream_chat` 在 `done` 前发 `sources` 帧
- [ ] `app/ai/service.py`：会话绑定知识库（读写 summary 的 `knowledgeBaseId`），未绑定时跳过
- [ ] `app/ai/chat/conversation_store.py`：`create_conversation`/`rename` 支持 `knowledgeBaseId` 参数
- [ ] 检索质量：`vector_store.search` 从客户端过滤改为 Milvus `expr`（`user_id == X and knowledge_base_id == Y`），保留客户端过滤作为降级
- [ ] 单测：工具注册表可见性、sources 帧组装、未绑定会话不触发检索

### 阶段 4 · token 切分 + 重建索引（`fix/ai-chunker-token`）

- [ ] `pyproject.toml`：`tiktoken` 从传递依赖改为直接依赖（**需用户单独授权依赖变更**）
- [ ] `app/knowledge/chunker.py`：新增 `split_text_by_tokens(text, model, size, overlap)`；保留句读边界回扫；`service.upload_document` 切换调用
- [ ] `app/core/config.py`：`rag_chunk_size` 语义改为 token 数（默认 400 token / 重叠 80），`rag_chunk_overlap` 同步；注释写清口径变更
- [ ] 重建路径：`KnowledgeService` 补 `reindex_document`（删 chunk → 删向量 → 重切 → 重嵌入），复用 `biz_knowledge_chunk_task` 的 `REINDEX(3)` 类型
- [ ] `app/knowledge/router.py`：`POST /knowledge/documents/{id}/reindex`
- [ ] 迁移脚本：遍历存量文档批量重建（脚本放 `apps/agent/scripts/`，**生产执行前用户确认**）
- [ ] 对照记录：重建前后同 query 的检索结果快照（文档化到本任务末尾）

### 阶段 5 · 登记项（不排期，按需拆分）

- [ ] 上下文压缩：超 `chat_max_messages` 时模型摘要替代截断
- [ ] 会话持久化到 MySQL（`biz_ai_conversation` / `biz_ai_conversation_message`，alembic 新迁移）
- [ ] 聊天 prompt 结构化：字符串拼接 → messages 数组（含 ToolMessage）
- [ ] 模型降级链：供应商失败按配置顺序回退
- [ ] 停止生成：后端感知断连并落 call_log
- [ ] 配额与限流
- [ ] 混合检索（向量 + ngram 全文）+ rerank
- [ ] 提示词版本化

## 三、其他关联待办

- [ ] **文章模块 · AI 草稿辅助**：接 apps/agent 域（新场景），供 admin 编辑页内嵌 AI 面板调用（关联 admin TODO）
- [ ] **清理过期注释**：各模块「对齐 Java AiServiceImpl / AiGateway」等历史注释（Java 侧已无 AI 代码）

## 四、回滚说明（`docs/specs/ai-enhancement/spec.md` 相关阶段）

- 每阶段独立分支 + 独立提交：出问题整批 revert。
- 阶段 1 的 alembic 迁移只加列、不改语义，回滚可保留列（无数据风险）。
- 阶段 4 切分口径变更影响存量向量：重建前先备份 chunk 表与 Milvus collection（collection 名可配，可并存新旧 collection 做对照）。
