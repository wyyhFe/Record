# AI Agent 接入规划（LangGraph → A2A）

> 本文档是分批执行的总规划，供跨会话使用。每个批次开新会话时，让 AI 先读本文档与《docs/CONVENTIONS.md》，再执行对应批次。
> 批次状态在文末「执行进度」区维护，完成一批更新一次。

---

## 1. 背景与目标

- 现状：`apps/agent`（FastAPI, 端口 18100）是轻量 LLM 网关——provider 抽象、SSE 流式、简单 prompt。会话历史存 Redis（ConversationStore）。
- 目标：引入 **LangGraph** 把 AI 从「单轮问答」升级为「多步编排的 Agent」：
  - Phase 1（Batch 1~4）：LangGraph 单 Agent + 工具调用 + 状态持久化
  - Phase 2（Batch 5）：**A2A Server** 暴露（a2a-sdk，AgentCard 技能声明）
  - Phase 3（Batch 6）：多 Agent 协作（supervisor 编排）+ 主动式定时任务
- 三层协议分工（记住这句）：**MCP = agent↔工具生态；A2A = agent↔agent；LangGraph = 单 agent 内部编排**。三者互补。

## 2. 现状架构速览（新会话必读）

```
前端 H5 (apps/web, Vite+Vant, 13000)
   │  SSE (events: message / reasoning / error)
   ▼
apps/agent (FastAPI 18100 host → 容器 8100, uv + pydantic-settings)
   ├─ app/ai/providers/model_factory.py  # LangChain ChatOpenAI / ChatAnthropic 统一模型工厂
   ├─ app/ai/providers/registry.py / service.py  # 系统内置供应商（admin 维护，is_default 优先）
   ├─ app/ai/chat/conversation_store.py  # Redis 会话历史
   ├─ app/ai/chat/call_log.py  # 调用日志（雪花 id: app/core/common/id_gen.py）
   ├─ app/ai/chat/prompts/     # system.md / style-spec.md / tag-suggest/
   └─ INTERNAL_TOKEN           # agent → Java 内部接口鉴权
   ▼
apps/server (Java SpringBoot 18080, MyBatis-Plus, Flyway V1 单基线)
   └─ 业务 API（日记/打卡/纪念日/标签/知识库...）
```

关键约束：

- 供应商：sensenova（默认）+ DeepSeek。**sensenova 对 function calling 的支持未验证**（Batch 1 前置任务）。
- SSE 帧协议（前端已实现 message/reasoning/error 的解析与渲染）。
- 生产库 `123.207.210.150:3306/recordlife` **严禁 DROP**。
- 线上 `.env` 需配置：`APP_AI_PROVIDER_KEK`、`INTERNAL_TOKEN`。
- git 纪律见《docs/CONVENTIONS.md》：每批新建 fix 分支 → 服务器验证 → merge --ff-only → push main（bot 自动发版）；一个批次一个提交；skip-worktree 3 文件永不提交。

## 3. 目标架构

```
前端 SSE ── FastAPI (apps/agent)
              ├─ 保留: provider 鉴权 / call_log / Redis / internal_token 调 Java
              └─ 新增 app/ai/graph/
                      ├─ state.py        # GraphState (TypedDict + reducer)
                      ├─ nodes.py        # chatbot 节点 / tool 执行节点
                      ├─ tools.py        # 工具注册表（HTTP → Java 内部 API）
                      ├─ checkpointer.py # RedisSaver 封装
                      └─ builder.py      # StateGraph 组装 + 编译单例
              LangGraph Model 层: providers/model_factory.py
              （OpenAI 兼容 ChatOpenAI / Anthropic ChatAnthropic 统一构造，支持工具绑定）
```

SSE 帧扩展（新增两种，前端加渲染）：

- `tool_call`：`{name, args}` — agent 即将执行工具（前端折叠条「正在查询记录…」）
- `tool_result`：`{name, summary}` — 工具返回摘要（详情折叠可展开）

## 4. 场景清单（按类分组，标 Phase）

### 一、对话式查询（只读）

| #   | 场景     | 用户说                 | 工具                | Phase |
| --- | -------- | ---------------------- | ------------------- | ----- |
| 1   | 查日记   | "我上次去武汉写了什么" | 日记检索+摘要       | B2    |
| 2   | 查打卡   | "这周背单词坚持几天"   | 打卡统计            | B2    |
| 3   | 查纪念日 | "爸妈生日还有多久"     | 纪念日列表+日期计算 | B2    |
| 4   | 综合问答 | "我最近心情怎么样"     | 跨模块聚合          | B4    |

### 二、记录自动化（写操作，需确认机制）

| #   | 场景           | 用户说                 | 说明                           | Phase |
| --- | -------------- | ---------------------- | ------------------------------ | ----- |
| 7   | 口语转日记     | "和朋友爬山，累但开心" | 日记草稿（不落库，前端确认卡） | B3    |
| 8   | 一句话建打卡   | "加个每天喝水的打卡"   | 创建任务（写⚠️）               | B6    |
| 9   | 一句话建纪念日 | "记下 15 号交房租"     | 创建纪念日/提醒（写⚠️）        | B6    |

### 三、内容创作辅助

| #   | 场景          | 说明                   | Phase |
| --- | ------------- | ---------------------- | ----- |
| 11  | 照片配文      | 视觉模型→日记段落/文案 | B6    |
| 12  | 生活周报/月报 | 全模块数据→图文报告    | B6    |
| 13  | 那年今日导语  | 怀旧文案生成           | B6    |

### 四、整理与洞察

| #   | 场景           | 说明                  | Phase |
| --- | -------------- | --------------------- | ----- |
| 14  | 标签治理       | 重复/孤儿标签合并建议 | B6    |
| 16  | 情绪趋势       | 日记情感曲线          | B6    |
| 17  | 回收站清理建议 | 过期内容批量建议      | B6    |

### 五、主动式 Agent（定时+推送）

| #   | 场景     | 说明                       | Phase |
| --- | -------- | -------------------------- | ----- |
| 18  | 语义提醒 | "周三提醒我交房租"         | B6    |
| 19  | 早晨简报 | 定时：天气+打卡+纪念日推送 | B6    |
| 20  | 智能督促 | 打卡中断归因与调整建议     | B6    |

### 六、A2A 阶段（对外协作）

| #   | 场景           | 说明                                   | Phase |
| --- | -------------- | -------------------------------------- | ----- |
| 21  | 暴露 agent     | AgentCard 发布 diary_draft / chat 技能 | B5    |
| 22  | 消费外部 agent | 天气/日程 agent 接入                   | B6    |
| 23  | 多 agent 协作  | supervisor：周报 agent 委派子 agent    | B6    |

## 5. 分批执行计划

> 每批 = 一个 fix 分支 + 一个提交 + 服务器验证一轮。
> 新会话开工模板：`读 AGENTS.md、docs/CONVENTIONS.md、todos/agent/agent-integration-plan.md，执行 Batch N，执行 Batch N`。

### Batch 1 — LangGraph 骨架（纯图跑通，无工具）

- **目标**：现有 AI 聊天改走 LangGraph 执行路径，行为不变（回归基线）。
- **前置验证**：sensenova OpenAI 兼容端点的 function calling 支持度（curl 实测）；不支持 → 工具图固定走 DeepSeek，纯聊天留 sensenova（写进 config）。
- 改动：
  - `apps/agent/pyproject.toml`：+ `langgraph` `langchain-openai`（uv）
  - 新增 `apps/agent/app/ai/graph/{state,nodes,builder}.py`
  - `apps/agent/app/ai/service.py`：stream_chat 分支到图执行；SSE 帧桥接（LangGraph stream_mode messages/updates → message/reasoning/error）
  - `apps/agent/app/ai/config.py`：+ 图相关配置项
- **验收**：现有聊天/流式/思考面板全部行为不变；py_compile + vue-tsc 通过。
- 分支名：`fix/langgraph-b1`

### Batch 2 — 工具层 + 首个只读工具（查日记）

- **目标**：#1 查日记场景上线；SSE 新增 tool_call/tool_result 帧；前端渲染。
- 改动：
  - 新增 `apps/agent/app/ai/graph/tools.py`：工具注册表 + `InternalClient`（HTTP → Java，INTERNAL_TOKEN）
  - `nodes.py`：tool 节点 + 最大轮数保护（防死循环）
  - 前端 `apps/web/src/views/ai/index.vue`：tool_call/tool_result 折叠条渲染
  - `apps/agent/app/ai/call_log.py`：工具调用日志（scene=agent_tool）
- **验收**："我上次去武汉写了什么" → 正确回答，前端可见工具执行过程。
- 分支名：`fix/langgraph-b2`

### Batch 3 — 写工具 + 人工确认（日记草稿）

- **目标**：#7 口语转日记。覆盖草稿流工具形态。
- 设计要点：
  - 日记草稿：agent 产出结构化草稿（标题/正文/标签/心情建议）→ 前端预填编辑页
- 改动：
  - `tools.py`：+ `draft_diary`（解析型工具，不直接写库）
  - 前端：编辑页预填逻辑
- **验收**：草稿链路跑通；错误输入（歧义）有友好回退。
- 分支名：`fix/langgraph-b3`

### Batch 4 — 会话状态升级（RedisSaver + 记忆）

- **目标**：多轮上下文由 LangGraph checkpointer 管理，替换/兼容 ConversationStore。
- 改动：
  - 新增 `graph/checkpointer.py`（RedisSaver，复用现有 Redis 连接配置）
  - 历史接口兼容：`GET /ai/conversations/{id}/messages` 仍从 Redis 读（checkpointer 与展示存储双写或迁移，实施时定）
  - #5 综合问答：+跨模块聚合工具
- **验收**：跨轮指代（"那上个月呢？"）正确；会话切换/重命名/删除不回归。
- 分支名：`fix/langgraph-b4`

### Batch 5 — A2A Server（技能暴露）

- **目标**：lifeRecord agent 成为标准 A2A Server。
- 改动：
  - `pyproject.toml`：+ `a2a-sdk`（实施时核对最新版本与协议字段，AgentCard 路径/JSON-RPC 细节以官方文档为准）
  - 新增 `apps/agent/app/a2a/`：AgentCard（技能：diary_draft / chat）、JSON-RPC over HTTP(+SSE) 端点，挂载到 FastAPI 子路由
  - 文档：对外技能说明
- **验收**：用官方 A2A 客户端/调试工具能发现 AgentCard 并完成一次技能调用。
- 分支名：`fix/a2a-b5`

### Batch 6 — 多 Agent + 主动式（Phase 3 按需拆分）

- supervisor 编排（#23）、定时简报（#19）、其余场景按当时优先级拆小批执行。
- 分支名：届时另定（拆成 b6a/b6b...）

## 6. 并行协作规约（多会话 / Git worktrees）

当多个会话并行执行批次时（每会话各自 worktree + 独立 fix 分支），遵守以下三条硬规矩：

1. **文件所有权**：每批次独占自己的文件，禁止直接修改其他批次负责的文件
   - B1: `graph/state.py` `nodes.py` `builder.py`；B2: `graph/tools.py` + Java internal 端点；B3: 前端确认卡组件
2. **接口先行**：并行开工前，共享契约（工具名/入参/返回结构）先写进本规划文档定死，各批次照契约独立实现
3. **接缝文件独占**：`service.py` `index.vue` `config.py` 等共享文件指定唯一 owner（B1）；其他批次并行期间不碰，把自己的改动写成「接缝变更说明」（记在 commit message 或本文档），等 owner 批次合并后再 rebase 补上

配套协作机制：

- **push 即广播**：每完成一个原子改动立即 commit + push 自己的分支（无自动跨会话通知，靠 git fetch 拉取）
- **调度员**：由用户在各会话间传递「对方已完成」信号；会话可随时 `git fetch` + `git log origin/<branch>` 验证对方进度
- **跨会话查询**：用 Session search 搜对方会话记录（决策依据/为什么这样做），用 git 看对方分支代码
- **合并顺序**：统一按 B1→B2→B3→B4 串行 merge --ff-only；弱冲突批次合并前先 rebase 到最新 main

### 6.1 共享契约 v1（并行开工前定死，改动须先更新本节）

并行会话以本节契约为唯一事实来源，各批次照此独立实现，禁止各自猜接口。

#### 6.1.1 SSE 新增帧格式

复用现有 `format_sse(event, data)`（`apps/agent/app/ai/service.py:31`）与前端 `parseSseBuffer`
（`apps/web/src/api/ai.ts:80`，事件名路由机制天然支持新增事件）。新增两种事件：

```
event: tool_call
data: {"name": "<工具名>", "args": {<工具入参对象>}}

event: tool_result
data: {"name": "<工具名>", "summary": "<一行人类可读摘要>", "ok": true|false}
```

约束：

- `data` 必须是**单行合法 JSON**（`json.dumps(..., ensure_ascii=False, separators=(",", ":"))`）；
  前端 parseSseBuffer 按 `\n\n` 分块、按行 `data:` 拼接，多行 JSON 会破坏分帧。
- `tool_call` 在工具执行**前**发；`tool_result` 在执行**后**发，一一对应（同名配对）。
- `summary` ≤ 60 字符，详情不入 SSE（折叠条只展示摘要；如需详情后续再加 `detail` 字段）。
- 工具执行失败时 `tool_result.ok=false`，`summary` 写用户可读的失败原因；agent 自行决定是否继续。
- 旧前端不认识的 event 直接忽略（`parseSseBuffer` 回调里只处理 done/error/reasoning/message），
  新前端在 `apps/web/src/api/ai.ts` 的 SSE 回调分支加 `tool_call`/`tool_result` 两个 case。

#### 6.1.2 工具契约（B2/B3 依据）

工具即 LangGraph `ToolNode` 可调用的 Python 函数，注册在 `apps/agent/app/ai/graph/tools.py`
（B2 新建）。统一返回结构，节点层负责转 SSE 帧：

```python
@dataclass
class ToolResult:
    name: str
    ok: bool
    summary: str          # 对应 SSE tool_result.summary
    data: dict            # 结构化结果，供 LLM 组织最终回答
```

| 工具名            | 批次    | 类型 | 入参 schema                                         | 出参（ToolResult.data）                                                                      |
| ----------------- | ------- | ---- | --------------------------------------------------- | -------------------------------------------------------------------------------------------- |
| `draft_diary`     | B3      | 解析 | `{text: str}`（用户口语，如"和朋友爬山，累但开心"） | `{title, body, suggestedTags?: [str], moodHint?: str}`                                       |
| `query_diaries`   | B2 重做 | 只读 | `{keyword?, startDate?, endDate?, limit?}`          | `{keyword, startDate, endDate, count, items: [{title, summary, date, mood}]}`                |
| `query_checkins`  | B2 重做 | 只读 | `{startDate?, endDate?}`                            | `{startDate, endDate, count, items: [{taskName, completedDays, totalDays, completionRate}]}` |
| `query_memorials` | B2 重做 | 只读 | `{days?}`                                           | `{days, count, items: [{title, memorialDate, daysUntil}]}`                                   |

实现依据：

- `draft_diary` 走本地规则解析，不直接写库；前端拿到结构化草稿后预填日记编辑页。
- 内部鉴权：`X-Internal-Token` 头（`InternalTokenInterceptor`），值与 agent 侧 `INTERNAL_TOKEN` 同源。

#### 6.1.3 接缝变更说明模板

接缝文件 owner（B1）合并回 main 后，等待方批次 rebase 并按下表补齐。写在本节或各批 commit message 均可：

```
【接缝变更】批次B<N> → 文件 <相对路径>
- 需求：<一段话>
- 变更点：<逐条列出在接缝文件中的具体改动位置与内容>
- 依据契约：6.1.x 第 <条>
```

当前待补接缝（合并后清掉）：

- ~~B2 → `apps/web/src/api/ai.ts` + `apps/web/src/views/ai/index.vue`：SSE 回调加 tool_call/tool_result 分支 + 折叠条渲染（契约 6.1.1）~~ 已补（main@1e68c35：ai.ts parseToolFrame 分发 + index.vue 工具执行折叠条）
- B3 → 前端日记编辑页：草稿预填逻辑（契约 6.1.2 的 `draft_diary` 出参）——已由 B3 自挂（`applyAiDraftPrefill`）

#### 6.1.4 会话分工与端口纪律

| 会话 | 批次 | worktree/分支      | 独占文件                                                                      | 可动接缝文件？                |
| ---- | ---- | ------------------ | ----------------------------------------------------------------------------- | ----------------------------- |
| 1    | B1   | `fix/langgraph-b1` | graph/{state,nodes,builder}.py + service.py/config.py/index.vue（接缝 owner） | 是                            |
| 2    | B2   | `fix/langgraph-b2` | graph/tools.py + Python 图侧帧输出                                            | 否（前端改动按 6.1.3 记接缝） |
| 3    | B3   | `fix/langgraph-b3` | 前端确认卡组件（新建文件）+ tools.py 中 B3 新增的两个解析型工具               | 否                            |
| 4    | B4   | `fix/langgraph-b4` | checkpointer.py                                                               | 否，**等 B1 合并后再开工**    |

- 服务验证不并行：18100/18080/13000 端口全局唯一，本地开发期只跑 py_compile / 单测 / vue-tsc，
  起服务做联调时独占整套（告知调度员），验证完立即停。
- 合并顺序 B1→B2→B3，每批合并前 rebase 最新 main；B4 在 B1 合并后新开会话。

## 7. 风险与回滚

| 风险                                   | 对策                                                       |
| -------------------------------------- | ---------------------------------------------------------- |
| sensenova 不支持/劣化 function calling | Batch 1 前置验证；工具图路由 DeepSeek                      |
| LangGraph 依赖与 uv/锁文件冲突         | Batch 1 单独提交，出问题可整批 revert                      |
| 工具死循环                             | 图内最大轮数 + call_log 观测                               |
| 写操作误伤                             | 两段式确认，agent 永不直接写库                             |
| SSE 协议破坏前端                       | tool_call/tool_result 为纯新增帧，旧前端忽略未知事件即兼容 |
| A2A 协议迭代快                         | Batch 5 实施时以官方文档为准，不按本文档记忆硬编码         |

## 8. 执行进度（每批完成后更新）

- [x] Batch 1 LangGraph 骨架（fix/langgraph-b1@27abce4，已并 main）
- [x] Batch 2 工具层 —— 已重做：新增 `query_diaries` / `query_checkins` / `query_memorials` 只读工具（经 report_client）。原始说明：原交付 `fix/langgraph-b2@6b9087c`（main@1e68c35）含的旧业务查询工具随对应功能下线（`b603567`）一起删除；现 `apps/agent/app/ai/graph/tools.py` 注册表只剩 Batch 3 的 `draft_diary`，**没有任何读取业务数据的只读工具**，本批验收标准（问"我上次去武汉写了什么"能查日记）已无法通过。重做范围见 §9。
- [x] Batch 3 写工具 + 确认（fix/langgraph-b3@b57be96，已并 main；确认卡组件+解析型工具已交付）
- [ ] Batch 4 会话状态升级（未开工）
- [x] 2026-12-17 清理与整改（chore/agent-cleanup）：清理旧业务残留文案；下线 AI 润写（agent+H5）；下线用户级供应商；tool 帧改 LangGraph custom stream 并删除 `pending_tool_frames`；只读工具补齐；统一模型调用层（删除 gateway.py，新增 langchain-anthropic）；目录按领域内分层重整。
- [ ] Batch 5 A2A Server
- [ ] Batch 6 多 Agent / 主动式（待拆）

## 9. Batch 2 重做范围（只读业务查询工具）

域分割要求：agent 不直连业务表，只走 `report_client` → Java internal 只读接口。现有 `apps/agent/app/ai/report_client.py` 已封装 `/internal/report/{diaries,checkins,memorials}` 三个端点，但只被周报服务使用，未进图工具注册表。

- [x] `graph/tools.py` 新增只读工具（统一 `ToolResult`、失败收口 `ok=False`）：
  - `query_diaries`（关键字/日期区间，返回摘要+日期，不返回全文以免撑爆上下文）
  - `query_checkins`（任务名 + 完成率）
  - `query_memorials`（未来 N 天）
- [x] userId 由 `run_tool` 后端注入，模型不可指定
- [x] 工具出参走 `ToolMessage` 回灌；无需确认卡（纯只读）
- [x] 单测：工具注册表可见性、report_client 失败时 `ok=False` 不抛穿透
- [x] 更新 §6.1 契约节：新增只读工具名清单
