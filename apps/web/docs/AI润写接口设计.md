# AI 润写接口设计 · `POST /api/ai/rewrite/stream`

> 关联：`docs/功能汇总清单.md` §〇 代码改动清单 ⑤、`lifeRecord-web/src/api/ai.ts`、`lifeRecord-server/modules/ai`
>
> **当前状态**：服务端已按本文档实现（Controller / DTO / Service / Prompt / 日志均已落地），前端 `streamAiRewrite()` 已在日记编辑页接入。
> 本文档既是**接口契约**（前端已按此编码），也是**实现说明 + 可选增强清单**。你自己重写实现时，只要满足第 2、3 节的契约即可，第 4 节以后是参考实现。

---

## 1. 场景与交互

| 项 | 说明 |
|---|---|
| 触发位置 | 写日记页正文输入框右下角「✨ AI 润写」浮动按钮 |
| 输入 | 当前正文全文（可先手动输入/粘贴） |
| 输出 | 流式逐字替换正文区域，用户可随时点「停止」 |
| 中止 | 前端 `AbortController.abort()` 断开连接 |
| 失败 | 恢复润写前的原文，Toast 提示 |

关键约束：**模型输出必须只包含正文**，不能带「好的，以下是润色后的版本：」这类前言，否则会被直接写进日记。这由第 5 节的两层提示词保证。

---

## 2. 接口契约

### 2.1 基本信息

| 项 | 值 |
|---|---|
| Method | `POST` |
| Path | `/api/ai/rewrite/stream`（服务端 `server.servlet.context-path=/api`） |
| Auth | `Authorization: Bearer <accessToken>`，走 JWT 过滤器；`SecurityConfig` 中 `/ai/**` 属于 `anyRequest().authenticated()` |
| Request `Content-Type` | `application/json` |
| Response `Content-Type` | `text/event-stream;charset=UTF-8` |
| 超时 | 客户端无数据 30s 视为失败；服务端上游建议 60s |

### 2.2 请求体

```json
{ "text": "今天去公园走了走，天气很好，心情也不错。", "mode": "polish" }
```

| 字段 | 类型 | 必填 | 约束 | 说明 |
|---|---|---|---|---|
| `text` | string | 是 | `@NotBlank`，`@Size(max = 5000)` | 待润写原文；服务端 `trim()` 后使用 |
| `mode` | string | 否 | 枚举 `polish` / `expand` / `shorten` | 缺省 `polish`；**非法值不报错，静默兜底 `polish`**（见 `normalizeRewriteMode`） |

`mode` 语义：

| mode | 含义 | 篇幅策略 |
|---|---|---|
| `polish` | 润色：保原意、通顺、有文采 | 与原文同量级 |
| `expand` | 扩写：补细节与感受 | ≈ 原文 1.5–2 倍 |
| `shorten` | 缩写：去冗余、保核心 | ≈ 原文一半 |

### 2.3 校验失败响应

`@Valid` 在进入 Controller 方法前触发，**不会**走 SSE，返回普通 JSON（HTTP 400）：

```json
{ "code": 400, "message": "待润写内容不能为空", "data": null }
```

前端当前只按 `response.ok === false` 统一提示 `润写请求失败（HTTP 400）`，不解析 body —— 契约上允许这样。

### 2.4 推荐响应头

```http
Content-Type: text/event-stream;charset=UTF-8
Cache-Control: no-cache
Connection: keep-alive
X-Accel-Buffering: no
```

`X-Accel-Buffering: no` 是给 nginx 的兜底（见第 9 节），Spring 不会自动加，可用 `ResponseEntity` 包一层或者直接在 nginx 侧配置。

---

## 3. SSE 事件协议

### 3.1 事件类型

| event | data | 语义 | 前端行为 |
|---|---|---|---|
| `message` | 文本分片（可能 1–5 个字） | 增量内容 | 追加到正文 |
| `done` | 固定 `DONE` | 正常结束 | 停止 loading，提示「润写完成」 |
| `error` | 错误文案 | 异常结束 | 回滚原文 + 报错 |

约定：
- 一次请求内 `message` 出现 0..N 次；
- `done` 与 `error` **互斥，且只能出现一次**，出现即代表流结束；
- `done` 之后不得再发 `message`。

### 3.2 原始报文示例

```
event:message
data:今天去公园走了走，

event:message
data:天气很好，阳光落在湖面上，

event:message
data:心情也跟着明朗起来。

event:done
data:DONE

```

> 注意：Spring 输出的是 `event:` 与 `data:` 两行 + 空行，字段名与值之间**没有空格**（`event:message`）。前端解析器已兼容有无空格两种情况。

### 3.3 解析规则（前端 `parseSseBuffer` 已实现）

1. 按 `\n\n` 切分事件块；先做 `\r\n → \n` 归一；
2. 块内逐行扫描：`event:` 设置事件名（缺省 `message`），`data:` 收集内容；
3. 同一事件多个 `data:` 行用 `\n` 连接；
4. 未闭合的尾部（半包）留到下一次 chunk 续接。

---

## 4. 后端实现设计（参考实现）

### 4.1 分层

```
AiController#streamRewrite          ← 只做参数绑定 + 取 userId
   └─ AiService#streamRewrite       ← 接口
        └─ AiServiceImpl#streamRewrite
             ├─ normalizeRewriteMode(mode)
             ├─ resolveRewriteSystemPrompt()   → prompts/ai/rewrite/system.md
             ├─ buildRewritePrompt(text, mode)
             ├─ requireChatClient()            → Spring AI ChatClient（ObjectProvider）
             ├─ sseEvent("message", chunk)
             └─ saveRewriteCallLog(...)        → ai_call_log, scene=DIARY_REWRITE
```

对应文件：

| 文件 | 位置 |
|---|---|
| Controller | `lifeRecord-server/src/main/java/com/record/modules/ai/controller/AiController.java:55-59` |
| DTO | `.../modules/ai/model/dto/AiRewriteRequest.java` |
| Service 接口 | `.../modules/ai/service/AiService.java:22` |
| Service 实现 | `.../modules/ai/service/impl/AiServiceImpl.java:133-160` |
| 提示词 | `lifeRecord-server/src/main/resources/prompts/ai/rewrite/system.md` |
| 日志字段 | `.../modules/ai/model/entity/AiCallLog.java` |

### 4.2 核心实现

```java
@Override
public Flux<ServerSentEvent<String>> streamRewrite(Long userId, AiRewriteRequest request) {
    long startTime = System.currentTimeMillis();
    String text = request.getText().trim();
    String mode = normalizeRewriteMode(request.getMode());
    StringBuilder replyBuilder = new StringBuilder();

    return requireChatClient().prompt()
            .system(resolveRewriteSystemPrompt())
            .user(buildRewritePrompt(text, mode))
            .stream()
            .content()
            .filter(StringUtils::hasText)          // 模型会吐空 chunk，滤掉
            .map(chunk -> {
                replyBuilder.append(chunk);
                return sseEvent("message", chunk);  // ServerSentEvent.builder(chunk).event("message").build()
            })
            .concatWith(Flux.defer(() -> {
                saveRewriteCallLog(userId, true, startTime, null);
                return Flux.just(sseEvent("done", "DONE"));
            }))
            .doOnError(error -> saveRewriteCallLog(
                    userId, false, startTime,
                    error != null ? error.getMessage() : "stream error"));
}
```

要点：

- **不落库**：润写结果不写 `diary` 表，只回给前端；用户点保存时走原有日记保存接口。
- **不做会话记忆**：与 `streamChat` 不同，润写是单轮无状态，不读写 Redis 会话。
- `replyBuilder` 目前只用于统计（可选），不参与响应；若要做「结果为空保护」可用它判断。
- `requireChatClient()` 返回 `ObjectProvider<ChatClient>` 取到的实例；未配置 key 时抛业务异常。

### 4.3 时序

```
H5                          Spring                      LLM
 │ POST /api/ai/rewrite/stream │                          │
 ├────────────────────────────>│ 校验 @Valid              │
 │                             ├─ 组装 system + user ────>│
 │                             │<──── chunk 1 ────────────┤
 │<── event:message            │                          │
 │<── event:message            │<──── chunk 2 ────────────┤
 │                             │  (客户端 abort 则断开)   │
 │<── event:done               │<──── [DONE] ─────────────┤
 │                             ├─ ai_call_log 落库        │
```

---

## 5. 提示词设计

润写效果 90% 取决于提示词。分两层：

### 5.1 系统提示词（`prompts/ai/rewrite/system.md`）

```text
你是日记润写助手，专门帮用户把随手记下的日记正文改写得更有文采、更通顺。

规则：
1. 只输出润写后的正文本身，不要输出任何解释、前言、标题或多余符号。
2. 保留原文的人称、语气、事实和情感，不要编造原文没有的内容。
3. 输出以中文为主，风格自然、真诚，符合个人日记的表达习惯。
4. 不要用 markdown 标题或项目符号堆砌，输出连贯的日记段落。
```

通过 `PromptTemplateLoader.resolve(null, "prompts/ai/rewrite/system.md")` 读取，支持外部文件覆盖（部署时改文件不用重新打包，取决于 `PromptTemplateLoader` 实现）。

### 5.2 用户提示词（`buildRewritePrompt`）

```text
请对下面这篇日记正文进行润写。

【润写要求】{modeHint}

【注意】
1. 只输出润写后的正文，不要输出任何解释、前言或标题。
2. 保留原文的人称、语气和事实，不要编造未提及的内容。
3. 用中文输出。

【原文】
{text}
```

`modeHint` 对照表：

| mode | hint |
|---|---|
| `polish` | 在保持原意的前提下润色文字，让表达更通顺、更有文采，不要改变事实与篇幅量级。 |
| `expand` | 在保留原有事实与情感的基础上适度扩写，补充细节与感受，篇幅约为原文的 1.5 到 2 倍。 |
| `shorten` | 在保留核心内容与情感的前提下精简文字，去掉冗余表达，篇幅约为原文的一半。 |

**为什么「只输出正文」要写两遍**（system + user）：单层提示词在小模型上约 5–10% 概率带前言；叠一层后基本为 0。这是本项目实测结论，别省。

---

## 6. 异常、超时与中断

| 场景 | 现状 | 建议 |
|---|---|---|
| `text` 为空 / 超 5000 | 400 JSON | 前端提交前就拦（已有 `if (!content.trim())` 提示） |
| 无 token / token 过期 | 401 JSON（`authenticationEntryPoint`） | 前端 401 拦截器会静默刷新重试，无需特殊处理 |
| 模型未配置 / 无 API key | `requireChatClient()` 抛异常 → 500，流直接断 | 建议映射为 503 + `error` 事件 |
| 上游超时 | 流挂起直到容器超时 | 建议 `timeout(Duration.ofSeconds(60))`，超时转 `error` |
| 客户端 abort | 连接关闭，Reactor 取消，模型请求释放 | 无需处理；不要在此场景记失败日志 |
| 模型返回空 | 只发 `done`，正文被清空 | **必须**补：`replyBuilder` 为空 → 发 `error` |

> 注意「客户端 abort」与「真实失败」在 `doOnError` 里都会命中，实际接入时建议用 `signalType` 区分，或只在 `onErrorResume` 里记失败。

---

## 7. 日志与审计

失败/成功都写 `ai_call_log`，与聊天共用一张表，用 `scene` 区分：

| 字段 | 值 |
|---|---|
| `account_id` | 当前用户 id |
| `scene` | `DIARY_REWRITE` |
| `provider` | `app.ai.active` 枚举名小写（`deepseek` / `zhipu` / `openai` / `dashscope`） |
| `success_flag` | 1 成功 / 0 失败 |
| `duration_ms` | 从进入 Service 到流结束 |
| `error_message` | `shortErrorMessage()` 截断后的错误摘要 |
| `called_at` | `LocalDateTime.now()` |

落库异常被 `catch (Exception ignored)` 吞掉——**日志失败不影响主流程**，这是刻意设计。

可选增强：把 `promptTokens` / `completionTokens` / `model` 也记进去（需要从 Spring AI `ChatResponse` 元数据取，`stream().content()` 拿不到，得改 `.chatResponse()`）。

---

## 8. 配置

```yaml
app:
  ai:
    active: ${APP_AI_ACTIVE:deepseek}      # openai / zhipu / deepseek / dashscope
    providers:
      deepseek:
        api-key: ${DEEPSEEK_API_KEY:}
      zhipu:
        api-key: ${ZHIPU_API_KEY:}
```

切换供应商只改 `app.ai.active`（或环境变量 `APP_AI_ACTIVE`）。`AiProviderEnvironmentPostProcessor` 会在启动时把激活供应商的 `base-url / chat-model / api-key` 注入 `spring.ai.openai.*`，业务代码零改动。

生产当前用智谱 `glm-4-flash`（见 AGENTS.md），单次润写成本可忽略。

没有配 key 时的行为：`ChatClient` bean 不存在 → `requireChatClient()` 抛业务异常 → 前端收到 500。**建议**改成 503 + 明确文案「AI 服务未配置」。

---

## 9. 部署（nginx SSE）

SSE 被打断的 99% 原因在网关缓冲。`/api/ai/` 必须关掉缓冲：

```nginx
location /api/ai/ {
    proxy_pass http://backend:8080/api/ai/;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_set_header Host $host;
    proxy_buffering off;      # 关键：不缓冲，chunk 立即下发
    proxy_cache off;
    gzip off;                 # 关键：gzip 会攒包
    proxy_read_timeout 300s;
    chunked_transfer_encoding on;
}
```

项目现状：AGENTS.md 记录 nginx 已为 SSE 关闭 `proxy_buffering`，`proxy_read_timeout 300s`。新加 `/api/ai/` 时确认命中同一条 location 或单独加。

前端 `fetch + ReadableStream` 方案不依赖 `EventSource`，所以**不需要** CORS 特殊头；开发期走 Vite 代理 `/api → 127.0.0.1:8080`。

---

## 10. 前端契约对齐（现状，勿改）

`lifeRecord-web/src/api/ai.ts:175-238`

```ts
export interface StreamAiRewriteOptions {
  text: string
  mode?: 'polish' | 'expand' | 'shorten'
  onMessage: (chunk: string) => void
  onDone?: () => void
  onError?: (message: string) => void
}

export function streamAiRewrite(options: StreamAiRewriteOptions): StreamController
```

- URL：`${API_BASE_URL}/ai/rewrite/stream`，`API_BASE_URL` 默认 `/api`；
- body：`{ text, mode: options.mode ?? 'polish' }`；
- `done` → `onDone`；`error` → `onError(dataText || '润写请求失败')`；其它非空 data → `onMessage`；
- 非 2xx → `onError('润写请求失败（HTTP xxx）')`；
- `close()` 置 `closed = true` 并 `abort()`，abort 引起的异常被吞掉不报错。

日记编辑页侧：`onAiRewrite()` 先备份原文到 `rewriteOriginal`、清空正文再开始流式写入；`onStopRewrite()` 或失败时用 `rewriteOriginal` 回滚。

---

## 11. 自测清单

### 11.1 curl

```bash
curl -N -X POST 'http://127.0.0.1:8080/api/ai/rewrite/stream' \
  -H 'Content-Type: application/json' \
  -H 'Authorization: Bearer <accessToken>' \
  -d '{"text":"今天去公园走了走，天气很好，心情也不错。","mode":"polish"}'
```

期望输出（顺序固定，条数不定）：

```
event:message
data:今天去公园散步，...

event:message
data:...

event:done
data:DONE
```

### 11.2 用例表

| # | 输入 | 期望 |
|---|---|---|
| 1 | 正常文本 + `polish` | 流式返回，末尾 `done`，正文与原文同量级 |
| 2 | 不传 `mode` | 等同 `polish` |
| 3 | `mode: "xxx"` | 不报错，按 `polish` 处理 |
| 4 | `text: ""` | 400 JSON，`message=待润写内容不能为空` |
| 5 | `text` 5001 字 | 400 JSON，`message=待润写内容不能超过 5000 字` |
| 6 | 不带 Authorization | 401 JSON |
| 7 | 中途关闭连接 | 服务端不再记录 success，模型请求释放（看日志） |
| 8 | `expand` | 结果明显变长（1.5–2 倍） |
| 9 | `shorten` | 结果明显变短（约一半） |
| 10 | 输出检查 | 无「以下是润色后的版本」等前言、无 markdown 标题 |

---

## 12. 可选增强（按优先级）

**P0（建议补，5 分钟）** —— 失败可感知：

```java
.concatWith(Flux.defer(() -> {
    String reply = replyBuilder.toString().trim();
    if (!StringUtils.hasText(reply)) {
        return Flux.just(sseEvent("error", "润写结果为空，请重试"));
    }
    saveRewriteCallLog(userId, true, startTime, null);
    return Flux.just(sseEvent("done", "DONE"));
}))
.onErrorResume(error -> {
    saveRewriteCallLog(userId, false, startTime, error.getMessage());
    return Flux.just(sseEvent("error", shortErrorMessage(error.getMessage())));
});
```

**P1**
- 上游超时：`.timeout(Duration.ofSeconds(60))` 并转 `error` 事件；
- 每用户并发限流 1 路（Redis `SETNX rewrite:{userId}`，TTL 60s），避免连点；
- 记录 token 用量与模型名（改 `.chatResponse()`）。

**P2**
- `mode` 扩展自定义语气（`温暖` / `简洁` / `文艺`），走同一个 hint 表；
- 前端「对比」模式：保留原文，左右 diff 后再决定采用；
- 润写结果支持「重试」按钮（携带上次 mode）。

---

## 附：与功能清单的对应

`docs/功能汇总清单.md` §〇 代码改动清单第 ⑤ 条「AI 润写需要后端支持」即本文档。前端改动已完成，服务端如按本文档实现（或核对现有实现），该条即可关闭。
