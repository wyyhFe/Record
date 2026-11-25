# AI 域分割本地验证清单（feat/python-agent → main）

域分割 7 步已全部完成并合入本地 `main`（`8880d5c`），领先 `origin/main` 9 个提交，**尚未推送**。
推送会触发 `docker-image.yml`（server + agent 双 GHCR 镜像）与 `release.yml`（semantic-release 发 v1.1.0），
属不可撤销的对外发布，因此先在本地逐项验证。

---

## 0. 环境准备

在根目录 `.env`（参考已更新的 `.env.example`）补齐两个新变量：

```dotenv
# 解密已有 biz_ai_* 供应商密钥（AES-256-GCM，与 Java 侧字节兼容）
APP_AI_PROVIDER_KEK=<任意 ≥32 字节随机串>
# Java ↔ Python 内部账本接口鉴权（内部账单分析跨域读取用）
INTERNAL_TOKEN=<任意随机串>
```

启动依赖（两种方式二选一）：

- **Docker Compose**：`docker compose up -d`（agent 容器 8100 / 宿主 18100，已加入 compose）
- **本地分别启动**：MySQL、Redis、Java 8080（`apps/server`）、agent 18100（`apps/agent` → `uv run uvicorn app.main:app --port 18100`）
- **测知识库额外需要**：Milvus（19530）+ 环境变量 `APP_AI_VECTOR_ENABLED=true`

---

## 1. AI 域健康检查

```bash
curl http://localhost:18100/agent/health
# 期望：{"status":"UP","service":"liferecord-agent","version":"0.1.0"}
```

OpenAPI：`http://localhost:18100/agent/docs`（应含 /agent/ai/_、/agent/knowledge/_ 路由）

---

## 2. 聊天 / 会话 / 润写（web 前端）

登录 web（`/agent` 已代理到 agent:8100），验证：

- [ ] 会话列表加载、新建会话、切换会话、删除会话
- [ ] 发送消息 → SSE 流式返回（增量渲染）
- [ ] 切换会话后上下文记忆连贯（Redis 会话记忆，TTL 7 天）
- [ ] 日记润写三档：润色 / 扩写 / 缩写

---

## 3. 账单分析（顺手回归月份选择器 bug）

- [ ] 选一个**有账单数据的月份**跑分析 → 支出/收入分类占比 + AI 总结正常返回
- [ ] **重点回归**：月份选择器现在真正生效（原 Java 只认 startDate/endDate，`{year,month}` 被忽略；
      Python 版两者都收，year/month 优先）
- [ ] 历史分析记录可翻页查看

---

## 4. 供应商管理

- [ ] 列表（系统供应商 + 用户绑定分开显示）
- [ ] 新建绑定（apiKey 走 AES-256-GCM 加密落库）、编辑（留空 apiKey 表示沿用旧密钥）
- [ ] 连通性测试（草稿 / 已绑定两种模式）
- [ ] 设默认 / 删除（删除默认项后自动提升剩余首个为默认）

---

## 5. 知识库 + RAG（需 Milvus）

- [ ] 建知识库（编码自动生成 / 指定，重名编码报错）
- [ ] 上传文档（PDF / DOCX / TXT / MD）→ 解析 + 向量化 → 状态变 VECTORIZED
- [ ] 检索（`/knowledge/search`）返回相关分块 + 相似度
- [ ] RAG 问答（`/knowledge/rag/ask`）基于文档回答 + 标注引用来源

---

## 6. Dashboard 回归

- [ ] 首页知识库数量统计正常（原 `KnowledgeBaseMapper` 已改为 `JdbcTemplate` 直查 `biz_knowledge_base`）

---

## 已通过的自动校验（CI 等价，均为绿）

| 检查                      | 结果                  |
| ------------------------- | --------------------- |
| agent `ruff check`        | All checks passed     |
| agent `mypy app`          | no issues in 34 files |
| agent `pytest`            | 55 passed             |
| server `mvnw compile`     | BUILD SUCCESS         |
| web `npm run type-check`  | PASS                  |
| admin `npm run typecheck` | PASS                  |

本地想复跑 agent 套件：`cd apps/agent && uv run ruff check . && uv run mypy app && uv run pytest -q`

---

## 验证通过后

确认无误后推送（会自动发版）：

```bash
git push origin main
```

或告诉我，由我执行推送。
