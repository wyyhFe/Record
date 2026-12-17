# AGENTS.md — AI 编码代理总指南

> 任何 AI 编码代理（DSH / Claude Code / 其他）在本仓库工作前先读本文件。
> 深入细节按需读：协作纪律见 [docs/CONVENTIONS.md](./docs/CONVENTIONS.md)，文档地图见 [docs/README.md](./docs/README.md)，各端细则见对应 `apps/<端>/AGENTS.md`。

## 1. 项目是什么

**lifeRecord**：单仓四端的个人生活记录系统（日历、日记、纪念日、知识库、AI 助手）。

| 端                 | 目录          | 技术栈                                            | 端口（dev）            | 细则                              |
| ------------------ | ------------- | ------------------------------------------------- | ---------------------- | --------------------------------- |
| 业务后端           | `apps/server` | Java 21 · Spring Boot 3.5 · MyBatis-Plus · Flyway | 18080（ctx `/api`）    | [AGENTS](./apps/server/AGENTS.md) |
| AI 域服务          | `apps/agent`  | Python 3.12 · FastAPI · SQLAlchemy · LangGraph    | 18100（前缀 `/agent`） | [AGENTS](./apps/agent/AGENTS.md)  |
| H5 用户端          | `apps/web`    | Vue 3.5 · Vite · Vant 4 · TS                      | 13000                  | [AGENTS](./apps/web/AGENTS.md)    |
| 后台（管理台+C端） | `apps/admin`  | Vue 3 · Element Plus（vue-pure-admin）            | pnpm dev               | [AGENTS](./apps/admin/AGENTS.md)  |

**域分割（最重要的一条架构规则）**：AI 全归 `agent`（拥有 `ai_*` / `knowledge_*` 表，alembic 迁移），业务全归 `server`（Flyway 迁移）。同一 MySQL 实例，**每张表只有一个写入方**；agent 需写业务数据时调 server 的 internal 接口（`INTERNAL_TOKEN` 鉴权），绝不直连业务表。

## 2. 仓库地图

```
lifeRecord-multi/
├── apps/
│   ├── server/          # Java 业务后端（modules 15 个业务模块 + common + integration + internal）
│   ├── agent/           # Python AI 域（app/ai 聊天/供应商/图、app/knowledge RAG、app/core 公共底座）
│   ├── web/             # H5（views 12 个页面域 + api 封装层 + 设计 token）
│   └── admin/           # 管理后台（vue-pure-admin 定制）
├── deploy/edge-nginx/   # 边缘 nginx（唯一对外入口 80/443，profile=edge）
├── docs/                # 文档中心（入口 docs/README.md）
│   ├── CONVENTIONS.md   # git 纪律与协作规范
│   ├── guide/           # 操作教程
│   ├── ops/             # 运维手册
│   ├── specs/           # 项目方案与设计文档
├── todos/               # 各端待办（agent / server / web / admin）
├── docker-compose.yml   # 全栈编排（MySQL/Redis/server/agent/web/admin + edge profile）
└── .github/workflows/   # CI（按路径过滤）+ docker-image + semantic-release
```

## 3. 红线（违反即事故）

1. **生产库严禁 DROP**：`123.207.210.150:3306/recordlife`。Flyway 全量基线 = `V1__baseline.sql` 唯一文件，禁止新增 V2+ 折叠历史。
2. **禁直接改 main**：fix/feat 分支 → push → 用户服务器验证 → `merge --ff-only` → push main（release bot 自动发版，gitmoji 决定版本号）。一个批次一个提交。
3. **skip-worktree 3 文件永不提交**：admin/web 登录预填、server `application.yaml`（本地预填凭据）。
4. **请求必须走封装层**：web 一律经 `src/api/*` + `request.ts`；agent 调 Java 走 `report_client`/`INTERNAL_TOKEN`；禁止散落裸 fetch/httpx。
5. **雪花 id**：无自增主键的表（如 `biz_ai_call_log`）由 `apps/agent/app/common/id_gen.py` 的 `next_id()` 生成，对齐 Java MyBatis-Plus ASSIGN_ID。
6. **SSE 帧协议是前后端契约**：`message / reasoning / tool_call / tool_result / error`，改协议先改 `todos/agent/agent-integration-plan.md` 契约节。
7. **env 改动必须 `up -d`**（重建容器），`restart` 不生效。
8. 提交信息 gitmoji + Conventional Commits（commitlint 强制），文件 UTF-8 无中文乱码。
9. **跨端同步**：改 server 或 agent 的库表/接口/DTO/文案，必须同批改完 admin 与 web(H5)，不许只改一端让前端落后。用户明确限定"只做某端"时除外，但交付里必须列出「未同步项」。细则见 §8。

## 4. 常用命令速查

```bash
# server（JDK 21）
cd apps/server && ./mvnw spring-boot:run      # 本地起服务
cd apps/server && ./mvnw verify               # 全量验证（单测无需 DB）

# agent（Python ≥3.12, uv）
cd apps/agent
uv sync --dev
uv run uvicorn app.main:app --reload --port 18100
uv run ruff check . && uv run mypy app && uv run pytest   # CI 同款

# web（Node ≥22）
cd apps/web && npm ci && npm run dev          # vite 13000，/api→18080 /agent→18100
npm run type-check                            # vue-tsc，改完必跑

# admin（pnpm）
cd apps/admin && pnpm install && pnpm dev && pnpm typecheck

# 全栈
cp .env.example .env && docker compose up -d --build
docker compose --profile edge up -d --build   # 含边缘 nginx（域名/HTTPS）
```

## 5. 关键链路（改 AI 功能前必读）

```
H5 (views/ai/index.vue, reactive ChatLine + parseSseBuffer)
  → vite proxy /agent（compress:false，防 gzip 缓冲）
  → FastAPI service.py stream_chat（SSE 逐帧）
  → model_factory（LangChain ChatOpenAI / ChatAnthropic，双协议统一）；图路径与直连路径共用
  → provider_registry：仅 admin 系统内置供应商，is_default 优先，API Key AES-256-GCM（crypto.py，KEK=APP_AI_PROVIDER_KEK）
  → LangGraph 图（app/ai/graph/）：state/nodes/tools/builder（tool 帧走 custom stream）
  → 工具 → Java internal 只读接口（report_client）
```

供应商由 admin 维护系统内置配置；会话历史/思考过程存 Redis（`app/ai/chat/conversation_store.py`）；调用日志 `app/ai/chat/call_log.py`（scene 区分场景）。

## 6. 跨会话协作

- **开工指令**：`读 AGENTS.md、docs/CONVENTIONS.md、todos/agent/agent-integration-plan.md，执行 Batch N`
- **并行开发**：文件所有权与接缝规约见 `todos/agent/agent-integration-plan.md` 第 6 节；用 Git worktrees 隔离，合并顺序 B1→B2→B3
- **查历史决策**：Session search（同工作区会话）+ Hindsight 记忆 + git log

## 7. 已知坑（历史事故，勿重蹈）

- vite proxy 必须 `compress:false`，否则 SSE 被缓冲成爆发输出
- sensenova 供应商侧吐流是爆发式（非逐 token），链路自身零缓冲——不是 bug 别瞎修
- uv venv shebang 会漂移：Dockerfile 构建期直接落 `/app/.venv` + `uv sync --python` 固定
- `mvn -Dlocal` 会丢 datasource 配置：本地直启用默认 dev profile + 环境变量覆盖
- MySQL/Redis 容器端口已对外放开（用户本地直连服务器库），改 compose 时勿收回

## 8. 跨端同步与 schema 权威源

**为什么单列一节**：AI 域的库表曾被"只改一端"拖成三方不一致（Flyway 基线 / alembic 迁移 / 两端前端字段），每轮开工都要重新读一遍全仓确认，把时间花在考古上。

### 8.1 库表权威源只有一个

- **MySQL 真实结构的权威描述 = `apps/server/src/main/resources/db/migration/V1__baseline.sql`**。用户已确认该文件与线上库一致。
- `apps/agent/alembic/versions/*` 是 agent 侧**同构的复制**，不是独立事实源。它的存在只为让"只跑 agent 也能建出库"这一条路可走。因此：
  - 改表时**先改 V1 基线**，再把 alembic 迁移对齐（新增一个迁移文件，或在 0001 里同步——0001 用 `CREATE TABLE IF NOT EXISTS`，老库不会被动）。
  - 发现基线里有、alembic 里没有的列/索引，视为 **alembic 落后 bug**，不是"可选差异"，必须补齐。
  - 禁止反过来：不许只改 alembic 不改基线。
- agent 的 ORM 模型（`app/knowledge/models.py` 这类）与 Pydantic schema，字段名/类型都必须能对上基线，不许自造。

### 8.2 四端同步的判定清单

改任何一处「字段 / 接口 / 枚举 / 文案」，按这张表逐项过：

| 变更类型  | server                             | agent                                 | web(H5)                                | admin                   |
| --------- | ---------------------------------- | ------------------------------------- | -------------------------------------- | ----------------------- |
| 加/改列   | `V1__baseline.sql` + entity/DTO/VO | alembic + ORM/schema（若归 agent 域） | 若出参暴露则改 `src/api/*` 类型 + 页面 | 同左 + 管理台表格列     |
| 加/改接口 | controller + service               | `report_client` 若消费                | `src/api/*` 封装 + 调用页              | 同左                    |
| 改枚举值  | enum 类 + Flyway 注释              | 对齐 int code                         | 展示映射                               | 展示映射 + 筛选下拉     |
| 改文案    | 后端返回文案                       | 提示词/兜底文案                       | 页面文案                               | 页面文案                |
| 改 SSE 帧 | —                                  | `service.py` + 契约节                 | `parseSseBuffer` + 渲染                | 若 admin 有 AI 页则同左 |

判定口径：**同一个用户可见的行为，四端要么都改，要么在交付里明确写「未同步项 + 原因」**。判断不了就问，不要默认"只改一端也行"。

### 8.3 交付时必须报

- 本批次实际改了哪几端；
- 若某端按用户指令未改，列出「未同步项」；
- 若发现历史遗留的跨端不一致，单独列出来（不要顺手改，先报告）。
