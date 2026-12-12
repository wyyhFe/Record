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
apps/agent (FastAPI 18100, uv + pydantic-settings)
   ├─ app/ai/gateway.py        # LLM 供应商 HTTP 客户端（anthropic/openai 两种 payload）
   ├─ app/ai/provider_registry.py / provider_service.py  # 供应商路由（is_default 优先）
   ├─ app/ai/conversation_store.py  # Redis 会话历史
   ├─ app/ai/call_log.py       # 调用日志（雪花 id: app/common/id_gen.py）
   ├─ app/ai/prompts/          # system.md / rewrite/ / tag-suggest/
   └─ INTERNAL_TOKEN           # agent → Java 内部接口鉴权
   ▼
apps/server (Java SpringBoot 18080, MyBatis-Plus, Flyway V1 单基线)
   └─ 业务 API（日记/账单/打卡/纪念日/标签...）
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
              LangGraph Model 层: ChatOpenAI(base_url=供应商端点, api_key=...)
              （gateway.py 保留不动，图内模型直连供应商端点）
```

SSE 帧扩展（新增两种，前端加渲染）：

- `tool_call`：`{name, args}` — agent 即将执行工具（前端折叠条「正在查询账单…」）
- `tool_result`：`{name, summary}` — 工具返回摘要（详情折叠可展开）

## 4. 场景清单（按类分组，标 Phase）

### 一、对话式查询（只读）

| #   | 场景     | 用户说                 | 工具                  | Phase |
| --- | -------- | ---------------------- | --------------------- | ----- |
| 1   | 查账     | "这个月吃饭花了多少"   | 账单流水查询+分类聚合 | B2    |
| 2   | 查日记   | "我上次去武汉写了什么" | 日记检索+摘要         | B2    |
| 3   | 查打卡   | "这周背单词坚持几天"   | 打卡统计              | B2    |
| 4   | 查纪念日 | "爸妈生日还有多久"     | 纪念日列表+日期计算   | B2    |
| 5   | 综合问答 | "我最近心情怎么样"     | 跨模块聚合            | B4    |

### 二、记录自动化（写操作，需确认机制）

| #   | 场景           | 用户说                 | 说明                           | Phase |
| --- | -------------- | ---------------------- | ------------------------------ | ----- |
| 6   | 自然语言记账   | "午饭花了 32"          | 解析→建流水（写⚠️）            | B3    |
| 7   | 口语转日记     | "和朋友爬山，累但开心" | 日记草稿（不落库，前端确认卡） | B3    |
| 8   | 一句话建打卡   | "加个每天喝水的打卡"   | 创建任务（写⚠️）               | B6    |
| 9   | 一句话建纪念日 | "记下 15 号交房租"     | 创建纪念日/提醒（写⚠️）        | B6    |

### 三、内容创作辅助

| #   | 场景          | 说明                           | Phase |
| --- | ------------- | ------------------------------ | ----- |
| 10  | 日记润写升级  | agent 化：带最近日记风格上下文 | B4    |
| 11  | 照片配文      | 视觉模型→日记段落/文案         | B6    |
| 12  | 生活周报/月报 | 全模块数据→图文报告            | B6    |
| 13  | 那年今日导语  | 怀旧文案生成                   | B6    |

### 四、整理与洞察

| #   | 场景           | 说明                  | Phase |
| --- | -------------- | --------------------- | ----- |
| 14  | 标签治理       | 重复/孤儿标签合并建议 | B6    |
| 15  | 消费预警       | 趋势分析→主动通知     | B6    |
| 16  | 情绪趋势       | 日记情感曲线          | B6    |
| 17  | 回收站清理建议 | 过期内容批量建议      | B6    |

### 五、主动式 Agent（定时+推送）

| #   | 场景     | 说明                       | Phase |
| --- | -------- | -------------------------- | ----- |
| 18  | 语义提醒 | "周三提醒我交房租"         | B6    |
| 19  | 早晨简报 | 定时：天气+打卡+纪念日推送 | B6    |
| 20  | 智能督促 | 打卡中断归因与调整建议     | B6    |

### 六、A2A 阶段（对外协作）

| #   | 场景           | 说明                                         | Phase |
| --- | -------------- | -------------------------------------------- | ----- |
| 21  | 暴露 agent     | AgentCard 发布 bill_query / diary_draft 技能 | B5    |
| 22  | 消费外部 agent | 天气/日程 agent 接入                         | B6    |
| 23  | 多 agent 协作  | supervisor：周报 agent 委派子 agent          | B6    |

## 5. 分批执行计划

> 每批 = 一个 fix 分支 + 一个提交 + 服务器验证一轮。
> 新会话开工模板：`读 AGENTS.md、docs/CONVENTIONS.md、docs/specs/agent-integration-plan.md，执行 Batch N，执行 Batch N`。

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

### Batch 2 — 工具层 + 首个只读工具（查账）

- **目标**：#1 查账场景上线；SSE 新增 tool_call/tool_result 帧；前端渲染。
- 改动：
  - 新增 `apps/agent/app/ai/graph/tools.py`：工具注册表 + `InternalClient`（HTTP → Java，INTERNAL_TOKEN）
  - `nodes.py`：tool 节点 + 最大轮数保护（防死循环）
  - Java 侧：如需聚合接口则补一个内部查询端点（`/internal/bills/summary` 之类，只读）
  - 前端 `apps/web/src/views/ai/index.vue`：tool_call/tool_result 折叠条渲染
  - `apps/agent/app/ai/call_log.py`：工具调用日志（scene=agent_tool）
- **验收**："这个月吃饭花了多少" → 正确回答，前端可见工具执行过程。
- 分支名：`fix/langgraph-b2`

### Batch 3 — 写工具 + 人工确认（记账 + 日记草稿）

- **目标**：#6 自然语言记账 + #7 口语转日记。覆盖三种工具形态（只读/写确认/草稿流）。
- 设计要点：
  - 写操作采用**两段式**：agent 返回「意图+解析结果」→ 前端确认卡（金额/分类/收支）→ 用户点确认 → 前端调普通 REST 建单（**不**经 agent 写库，安全边界最简单）
  - 日记草稿：agent 产出结构化草稿（标题/正文/标签/心情建议）→ 前端预填编辑页
- 改动：
  - `tools.py`：+ `parse_bill_intent` / `draft_diary`（均为"解析型"工具，不直接写库）
  - 前端：确认卡组件 + 编辑页预填逻辑
- **验收**：三类工具各跑通一条完整链路；错误输入（无金额/歧义）有友好回退。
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
  - 新增 `apps/agent/app/a2a/`：AgentCard（技能：bill_query / diary_draft / chat）、JSON-RPC over HTTP(+SSE) 端点，挂载到 FastAPI 子路由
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


> **2026-12-12 更新**：记账功能已下线，`query_bill_summary` / `parse_bill_intent` 两个工具及其 Java 内部接口
> （`/internal/ledger/*`）已随功能移除，下表对应行仅作历史契约留档；当前工具仅保留 `draft_diary`。

| 工具名               | 批次 | 类型 | 入参 schema                                                                                                                      | 出参（ToolResult.data）                                                                                                                |
| -------------------- | ---- | ---- | -------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| `query_bill_summary` | B2   | 只读 | `{userId: int, startDate: "YYYY-MM-DD", endDate: "YYYY-MM-DD", categoryId?: int, keyword?: string, limit?: int(默认50,最大200)}` | `{totalIncome, totalExpense, entries: [{id, entryDate, amount, direction, categoryId, categoryName, remark}], count}`                  |
| `parse_bill_intent`  | B3   | 解析 | `{text: str}`（用户原话，如"午饭花了 32"）                                                                                       | `{ok, amount?, direction? ("expense"/"income"), categoryName?, entryDateHint? ("YYYY-MM-DD"或相对描述), remark?, ambiguities?: [str]}` |
| `draft_diary`        | B3   | 解析 | `{text: str}`（用户口语，如"和朋友爬山，累但开心"）                                                                              | `{title, body, suggestedTags?: [str], moodHint?: str}`                                                                                 |

实现依据（历史留档；ledger 相关已于 2026-12-12 随记账下线移除，现仅剩 `draft_diary` 走本地规则解析）：

- 查账走 Java 内部接口 `GET /internal/ledger/range-entries`（`apps/server/.../internal/InternalLedgerController.java:37`，
  参数 `userId/bookId?/startDate/endDate/limit?`，返回 `List<LedgerEntryVO>`）；
  分类聚合（totalIncome/totalExpense/categoryName）由 Python 侧对 entries 归并完成，**B2 不要求 Java 新增聚合端点**；
  如 range-entries 满足不了再在 B2 内补 `/internal/ledger/summary`，改 Java 前先在此登记。
- 内部鉴权：`X-Internal-Token` 头（`InternalTokenInterceptor`），值与 agent 侧 `INTERNAL_TOKEN` 同源。
- `query_bill_summary` 的 userId 由后端会话上下文注入，不由 LLM 生成。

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
- B3 → 前端编辑页（日记/账单表单）：确认卡组件挂载与预填逻辑（契约 6.1.2 的 parse_bill_intent/draft_diary 出参）——日记编辑页已由 B3 自挂（applyAiDraftPrefill）；记账确认卡挂载待 B3 意图出参经 ai_intent 围栏出文本后接（后续批次）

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
- [x] Batch 2 工具层 + 查账（fix/langgraph-b2@6b9087c，已并 main；接缝变更已补，main@1e68c35）
- [x] Batch 3 写工具 + 确认（fix/langgraph-b3@b57be96，已并 main；确认卡组件+解析型工具已交付）
- [ ] Batch 4 会话状态升级（等 B1 已合并 ✓，可开工）
- [ ] Batch 5 A2A Server
- [ ] Batch 6 多 Agent / 主动式（待拆）
