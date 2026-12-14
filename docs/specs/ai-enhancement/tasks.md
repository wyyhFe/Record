---
title: AI 能力完善 —— 执行任务
type: tasks
status: Draft
owner: agent
created: 2026-12-13
updated: 2026-12-13
summary: spec.md 的分阶段可执行清单：token 计量 → 模型/推理切换 → RAG 进聊天 → token 切分与重建。阶段 0 为闸门。
scope: [apps/agent, apps/web, apps/admin]
repos: [Record]
batch: 每阶段独立 fix 分支（见各阶段）
related: [spec.md, ../agent-integration-plan.md]
---

# 执行任务

方案见 `spec.md`。依赖顺序：阶段 0（闸门）→ 1 → 2 → 3 → 4；阶段 5 为登记项，不排期。

## 阶段 0 · spike（闸门，先行）—— 待开始

- [ ] 用 curl 实测 sensenova / DeepSeek 的 OpenAI 兼容端点：流式请求带 `stream_options.include_usage=true` 是否返回 usage；不返回时是否报错
- [ ] 实测 Anthropic 协议供应商流式响应里 `message_start` / `message_delta` 的 usage 结构
- [ ] 实测 `reasoning_effort` 在各供应商的接受度（400 / 忽略 / 生效）
- [ ] 实测 `reasoning_content` 与 `reasoning_effort` 组合下的行为（思考型模型）
- [ ] **决策产出：每个供应商「usage 可采集 / reasoning_effort 可用」矩阵，写回 spec.md §5 风险表**

> 若某供应商不支持 usage：该供应商路径写 0 + `usageEstimated=false`，不阻断后续阶段。

## 阶段 1 · Token 计量 —— 待开始

分支：`fix/ai-usage`

### agent

- [ ] `app/ai/gateway.py`：`_iter_sse_tokens` 解析 usage（OpenAI `choices[].usage` / 顶层 `usage`；Anthropic `message_start.message.usage` + `message_delta.usage`），产出 `("usage", json)` 帧；`_build_payload` 流式请求补 `stream_options.include_usage=true`（按供应商能力开关）
- [ ] `app/ai/graph/nodes.py`：`build_chat_model` 显式传 `stream_usage=True`（自定义 base_url 下默认关闭，已核实）
- [ ] `app/ai/service.py`：`stream_chat` 收集 usage，在 `done` 前发 `usage` 帧；空回复/异常路径也尽量落日志
- [ ] `app/ai/call_log.py`：`_insert` 增 prompt/completion/total/reasoning token 参数
- [ ] `alembic/versions/0004_ai_usage_tokens.py`：`biz_ai_call_log` 加 4 列（`information_schema` 幂等检查，策略同 0003）
- [ ] `app/ai/conversation_store.py`：消息体加 `usage`；summary 加 `totalTokens` 累计
- [ ] `app/ai/schemas.py`：`AiChatRequest` 增可选 `reasoningEffort`、`knowledgeBaseId`

### web

- [ ] `src/api/ai.ts`：`StreamAiChatOptions` 增 `onUsage` 回调，`parseSseBuffer` 分发 `usage` 帧；请求体透传新参数
- [ ] `src/views/ai/index.vue`：`ChatLine` 增 `usage`；消息气泡下方显示「本轮 x / 累计 y tokens」；会话抽屉显示累计

### admin

- [ ] `src/views/business/ai-provider/index.vue`：models 编辑表格补 `contextWindow/maxTokens` 两列

> 阶段完成时写一行总结（实测的供应商矩阵 + 改动清单）。

## 阶段 2 · 模型切换 + 推理程度 —— 待开始

分支：`fix/ai-model-switch`

- [ ] `app/ai/provider_registry.py`：`AiModelSpec.parse` 补读 `context_window` / `max_tokens` / `supports_reasoning`；`ResolvedAiProvider` 增 `model_spec(requested_model)` 查询方法
- [ ] `app/ai/gateway.py`：`_build_payload` 的 max_tokens 取「请求模型 spec > 全局默认」；`reasoning_effort` 仅当 provider 声明支持时写入
- [ ] `app/ai/graph/nodes.py`：`build_chat_model` 同上取模型级参数与 reasoning_effort
- [ ] `app/ai/router.py` + `service.py`：`stream_chat` 透传 `providerId/model/reasoningEffort`
- [ ] `app/ai/schemas.py`：`AiProviderSaveRequest` 的 models 项已含 contextWindow/maxTokens，确认 VO 回显
- [ ] web `src/api/ai.ts`：请求体透传 `providerId/model/reasoningEffort`（当前 `streamAiChat` 只发 conversationId/message）
- [ ] web `src/views/ai/index.vue`：输入区上方模型选择器（供应商+模型+推理程度），选择随请求发送；会话切换时回显上次选择
- [ ] admin `src/views/business/ai-provider/index.vue`：模型编辑补 `supportsReasoning` 勾选（可选，缺省不传）

> 验收：同一会话内切换模型后下一轮生效；无推理能力的供应商不显示推理程度选择器。

## 阶段 3 · RAG 进聊天 —— 待开始

分支：`fix/ai-rag-chat`

- [ ] `app/ai/graph/tools.py`：新增只读工具 `search_knowledge`（参数 `{query, topK?}`），内部调 `KnowledgeService.search_chunks`；userId 由 `run_tool` 注入
- [ ] 工具可见性：`function_schemas()` 按会话绑定的 `knowledgeBaseId` 动态过滤（无绑定不暴露该工具）
- [ ] `app/ai/graph/nodes.py`：工具出参进 ToolMessage；回答引用由 `service.stream_chat` 在 `done` 前发 `sources` 帧
- [ ] `app/ai/service.py`：会话绑定知识库（读写 summary 的 `knowledgeBaseId`），未绑定时跳过
- [ ] `app/ai/conversation_store.py`：`create_conversation`/`rename` 支持 `knowledgeBaseId` 参数
- [ ] web `src/api/ai.ts`：`onSources` 回调 + `sources` 帧解析
- [ ] web `src/views/ai/index.vue`：引用来源可折叠列表（标题 + 片段 + 相关度），点击跳知识库详情（H5 暂无知识库页 → 先只读展示，跳转延期登记）
- [ ] 检索质量：`vector_store.search` 从客户端过滤改为 Milvus `expr`（`user_id == X and knowledge_base_id == Y`），保留客户端过滤作为降级
- [ ] 单测：工具注册表可见性、sources 帧组装、未绑定会话不触发检索

> 验收：绑定知识库后问「我上次记的 XX 是什么」，回答正确且带引用；未绑定会话行为不变。

## 阶段 4 · token 切分 + 重建索引 —— 待开始

分支：`fix/ai-chunker-token`

- [ ] `pyproject.toml`：`tiktoken` 从传递依赖改为直接依赖（**需用户单独授权依赖变更**）
- [ ] `app/knowledge/chunker.py`：新增 `split_text_by_tokens(text, model, size, overlap)`；保留句读边界回扫；`service.upload_document` 切换调用
- [ ] `app/config.py`：`rag_chunk_size` 语义改为 token 数（默认 400 token / 重叠 80），`rag_chunk_overlap` 同步；注释写清口径变更
- [ ] 重建路径：`KnowledgeService` 补 `reindex_document`（删 chunk → 删向量 → 重切 → 重嵌入），复用 `biz_knowledge_chunk_task` 的 `REINDEX(3)` 类型
- [ ] `app/knowledge/router.py`：`POST /knowledge/documents/{id}/reindex`
- [ ] 迁移脚本：遍历存量文档批量重建（脚本放 `apps/agent/scripts/`，**生产执行前用户确认**）
- [ ] 对照记录：重建前后同 query 的检索结果快照（文档化到本任务末尾）

> 验收：中文/英文文档 chunk 长度分布更均匀；同 query 检索命中质量不下降（人工对照）。

## 阶段 5 · 登记项（不排期，按需拆分）

- [ ] 上下文压缩：超 `chat_max_messages` 时模型摘要替代截断
- [ ] 会话持久化到 MySQL（`biz_ai_conversation` / `biz_ai_conversation_message`，alembic 新迁移）
- [ ] 聊天 prompt 结构化：字符串拼接 → messages 数组（含 ToolMessage）
- [ ] 模型降级链：供应商失败按配置顺序回退
- [ ] admin 用量统计页：按用户/场景/模型聚合 token 与耗时
- [ ] 成本估算：模型单价配置
- [ ] 停止生成：后端感知断连并落 call_log
- [ ] 配额与限流
- [ ] 混合检索（向量 + ngram 全文）+ rerank
- [ ] 提示词版本化

## 代码卫生（可随时做，不单独建分支）

- [x] 死代码处置（2026-12-14，`chore/agent-cleanup`）：删除 `tools.sse_content_frame`（连带单测）与 `config.rag_embedding_dimension`；`call_log._SCENE_BILL_ANALYSIS` 改名 `_SCENE_LIFE_REPORT`（函数 `save_life_report_call_log`）；`gateway.chat_vision` 与 `_build_vision_payload` 一并删除——用户确认不做图片识别，`vision_model` 列随 `0005_merge_user_provider` 迁移下线，§2 P1「图片理解」取消
- [x] 记账残留清理（2026-12-14）：admin `dashboard/index.vue` 的 `ledgerRows`/`dash-ledger*` 改名为 `statRows`/`dash-stat*`；纠正 `UserMergeServiceImpl` 关于 `biz_user_tag` 唯一键的过期注释（基线实际为 `(account_id, module_type, name)`）
- [x] 修正 `agent-integration-plan.md` §8 进度：Batch 2 标记为「部分失效，需重做」，并新增 §9 重做范围
- [ ] 清理过期注释：各模块「对齐 Java AiServiceImpl / AiGateway」（Java 侧已无 AI 代码）—— 随阶段 0b 结构重排一并做

## 回滚

- 每阶段独立分支 + 独立提交：出问题整批 revert。
- 阶段 1 的 alembic 0004 只加列、不改语义，回滚可保留列（无数据风险）。
- 阶段 4 切分口径变更影响存量向量：重建前先备份 chunk 表与 Milvus collection（collection 名可配，可并存新旧 collection 做对照）。
