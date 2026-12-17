# 待办事项（各端 TODO）

> 各端各自的待办集中放在这里；`docs/` 只放项目介绍、背景、方案与契约等文档。
> 本页是待办总入口，具体条目按端维护，完成一项勾选一项。

## 目录结构

```
todos/
├── README.md               # 本页：待办总入口 + 跨端约定
├── agent/
│   ├── TODO.md             # agent 端待办（AI 能力完善阶段任务、清理项）
│   └── agent-integration-plan.md  # AI Agent 接入规划 + 契约 + 批次进度
├── server/TODO.md          # server 端待办
├── web/TODO.md             # H5（apps/web）待办
└── admin/TODO.md           # 管理台 + C 端（apps/admin）待办
```

## 当前状态

| 端                            | 状态                                                                                   |
| ----------------------------- | -------------------------------------------------------------------------------------- |
| `apps/web`（H5）              | 日记、打卡、纪念日、那年今日、足迹、AI、公开日记、我的；type-check 通过                |
| `apps/admin`（管理台 + C 端） | 管理台完整；C 端已有今天/日记/打卡/纪念日/知识库/足迹/AI，缺少下列页面；typecheck 通过 |
| `apps/server`                 | 业务接口完整；compile 通过                                                             |
| `apps/agent`                  | AI 对话、生活周报、知识库 RAG、Agent 工具（4 个）；`ruff`/`mypy`/`pytest` 通过         |

## 跨端约定

- 一个需求涉及多端时，在各自端的 `TODO.md` 都登记一条，并互相注明关联（避免只改一端导致不同步）。
- 待办只记**还没做的**；已完成的勾选后可定期清理，历史沿革写进 `docs/reference/project-history.md`。
- 方案与背景文档仍在 `docs/specs/`；实现入口从各端 TODO 指向对应 spec。

## 验证

```bash
cd apps/web && npm run type-check
cd apps/admin && pnpm typecheck
cd apps/server && ./mvnw -q -o compile -DskipTests
cd apps/agent && uv run ruff check . && uv run mypy app && uv run pytest
```

## 永不触碰

- 生产库严禁 DROP
- `.env`、`application-dev.yaml` 本地凭据、skip-worktree 文件
- 新增 Flyway V2+（V1 是唯一迁移文件）
- CI workflow 文件
