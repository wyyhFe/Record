# CLAUDE.md

Claude Code 在本仓库工作时读这份；通用规则与全仓地图在 [AGENTS.md](./AGENTS.md)，本文件只放 Claude 特有的工作方式。

## 工作入口

1. 先读 [AGENTS.md](./AGENTS.md)（仓库地图、红线、命令速查、关键链路、已知坑）
2. 协作纪律：[docs/CONVENTIONS.md](./docs/CONVENTIONS.md)（分支验证制、一个批次一个提交、发版规则）
3. 各端待办：[todos/README.md](./todos/README.md)；AI Agent 规划与契约：[todos/agent/agent-integration-plan.md](./todos/agent/agent-integration-plan.md)
4. 各端细则：`apps/<端>/AGENTS.md`

## Claude 特有约定

- **Plan Mode 先行**：涉及多文件的改动、新增菜单/路由、发版相关操作，先列计划等用户确认再动手。
- **验证深度**：改完前端跑 `npm run type-check`（vue-tsc）；改完 agent 跑 `uv run ruff check . && uv run mypy app && uv run pytest`；改完 Java 跑 `./mvnw compile`。本地有全链路环境（vite 13000 / agent 18100 / 隧道 / Java 18080）可用 Chrome DevTools MCP 实测页面。
- **不碰的东西**：生产库（严禁 DROP）、skip-worktree 3 文件、`.env`、CI workflow 文件（用户未授权不改发版流程）。
- **提交**：gitmoji + Conventional Commits（commitlint 强制）；默认在 fix/feat 分支上工作，推分支即停，等用户服务器验证后再合 main。
- **上下文恢复**：新会话不要从 0 读项目——AGENTS.md + docs/ 文档中心 + git log 已覆盖 90% 背景；历史决策用会话搜索/记忆检索。
