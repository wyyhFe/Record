# CI/CD 与自动化全景

> 本文是 lifeRecord monorepo 自动化体系的完整说明，写给未来的自己（和任何接手的人）。
> 结构约定：四端 `apps/{server,web,admin,desktop}`，单主干 `main`，所有自动化按目录过滤。

## 总览

```
git commit ──► husky 钩子（本地）
               ├─ pre-commit：lint-staged 只格式化暂存文件（prettier / admin eslint）
               └─ commit-msg：gitmoji 提交信息校验
git push ────► GitHub Actions（远端）
               ├─ 4 条端级 CI：按 paths 过滤，只构建改动的端
               ├─ docker-image：server 镜像推 GHCR（仅 main）
               └─ release：semantic-release 自动发版（仅 main）
每周 ────────► Dependabot：6 个目录的依赖升级 PR（周一 北京 09:00）
```

## 1. 六条流水线（.github/workflows/）

| Workflow           | 触发             | paths 过滤          | 做什么                                 | 产物                                     |
| ------------------ | ---------------- | ------------------- | -------------------------------------- | ---------------------------------------- |
| `server-ci.yml`    | PR / push / 手动 | `apps/server/**`    | JDK21 + `./mvnw verify`（编译+单测）   | jar（仅 push 事件，保留 7 天）           |
| `web-ci.yml`       | PR / push / 手动 | `apps/web/**`       | npm ci + `npm run build`（含 vue-tsc） | dist                                     |
| `admin-ci.yml`     | PR / push / 手动 | `apps/admin/**`     | pnpm install + typecheck + build       | dist                                     |
| `desktop-ci.yml`   | PR / push / 手动 | `apps/desktop/**`   | npm ci + electron-vite build           | out/                                     |
| `docker-image.yml` | push main / 手动 | 非 docs/** 与 **.md | server 多阶段容器内编译 → 推 GHCR      | `ghcr.io/wyyhFe/record:latest` + `sha-*` |
| `release.yml`      | push main / 手动 | 非 docs/** 与 **.md | semantic-release 自动发版              | tag v*、GitHub Release、CHANGELOG        |

要点：

- **paths 过滤**：改 `apps/web` 不会空跑 server CI。每个提交只触发它动过的部分。
- **手动触发**：仓库页 Actions → 左侧选 workflow → Run workflow → main。6 条都配了 `workflow_dispatch`。
- **并发取消**：同分支新推送会自动取消还在跑的旧任务（concurrency 组）。

## 2. 本地提交钩子（husky + lint-staged + commitlint）

`npm install` 后根目录 `prepare` 脚本激活 husky（`core.hooksPath=.husky/_`），每次 `git commit` 自动执行：

**pre-commit → lint-staged（只处理暂存区文件）**

| 文件                             | 动作                                                       |
| -------------------------------- | ---------------------------------------------------------- |
| `*.json` `*.md` `*.yml` `*.yaml` | prettier --write（格式化并回写暂存区）                     |
| `apps/admin/**` 的 js/ts/vue     | admin 自己的 eslint --fix（node_modules 不存在则自动跳过） |

**commit-msg → commitlint（gitmoji 规则）**

格式：`<emoji> <type>(scope): subject`，header ≤ 108 字符。
不合规直接拒绝，例如 `chore: update deps` ✗、`🔨 build(ci): bump deps` ✓。

### 版本号影响速查（gitmoji → semver）

| 影响               | emoji                                              |
| ------------------ | -------------------------------------------------- |
| major（不兼容）    | 💥                                                 |
| minor（新功能）    | ✨                                                 |
| patch（修复/优化） | 🐛 🚑️ 🔒 ⚡ 🎨 ♻️ 🔧 💄 🌐 ✏️ 🥅 ♿ 🚸 💬 👽 🔥 ⏪️ |
| **不发版**         | 🔨（构建/CI） 📝（文档） 👷 💚 ✅ 🚧 🙈            |

也就是说：日常 `🔨/📝` 提交不会触发发版；只有真正的 `✨/🐛/...` 才会打 tag。

## 3. 自动发版（release.yml）

push main 时：

1. `fetch-depth: 0` 全量取回 + **tag 可达性守卫**（最新 `v*` tag 必须在 main 历史上可达，防历史重写后误发 1.0.0）；
2. 在 `$RUNNER_TEMP/sr` 隔离安装 semantic-release@24 + gitmoji 插件 + changelog + github；
3. 按上表从提交信息推版本号 → 打 tag → 建 GitHub Release（release notes）；
4. 解析 "the next release version is X.Y.Z" → 生成 CHANGELOG.md → **github-actions[bot] 直接 commit 回 main**（`:memo: docs(changelog)`，不触发发版与 CI）。

实测闭环：`✨ init → tag v1.0.0 + Release → bot 提交 :memo: CHANGELOG 回 main`。

## 4. Dependabot（依赖升级）

- 范围 6 处：根 npm / apps/web / apps/desktop / apps/admin(pnpm 兼容) / apps/server(maven) / github-actions。
- 频率：每周一次，**固定 `time: '01:00'` UTC = 北京时间周一上午 09:00**（不填 time 时 GitHub 自选时间，曾落在凌晨 2-3 点）。
- 同目录升级合并为一条 PR（groups），减少噪音。

### 怎么读 Dependabot 的红叉

Dependabot 开的每条 PR 会触发对应端的 CI —— **红叉 = "这个升级会弄坏构建"，别合并**，等 Dependabot 自己跟进或手动处理；绿了才值得合。这不是"你的 CI 坏了"，而是升级验证机制在替你把关。

## 5. 部署

| 路径      | 用法                                                                                                  | 适用                      |
| --------- | ----------------------------------------------------------------------------------------------------- | ------------------------- |
| GHCR 镜像 | 服务器 `docker pull ghcr.io/wyyhFe/record:latest` 后 compose 起                                       | 有外网的服务器            |
| 部署脚本  | `apps/server/scripts/deploy-backend-docker.bat`（打 tar 源码 → scp → 远端 compose up --build → 探活） | 内网/直连 123.207.210.150 |
| 本地全栈  | 根目录 `docker compose up --build`（web :13000 / admin :18848/admin/ / server :18080）                | 本机开发验证              |

数据库/Redis 本地起法：`docker compose up -d mysql redis`（其余服务不进容器）。
桌面端（Electron）不进容器，按端本地 `npm run dist:win` 打包。

## 6. 常用命令速查

```bash
# server
cd apps/server && ./mvnw verify            # 编译+单测（无需数据库）
cd apps/server && ./mvnw spring-boot:run   # 本地跑（默认 dev profile）

# web / desktop（npm）
cd apps/web && npm run dev | build

# admin（pnpm）
cd apps/admin && pnpm dev | pnpm build | pnpm typecheck

# 提交信息预检
echo "✨ feat(server): xxx" | npx commitlint
```

## 7. 故障排查实录

### 案例：CI 报 aop 版本缺失，本地全绿（2026-11-24 已修复）

现象：GitHub Actions 上 `mvnw verify` 模型构建阶段报
`'dependencies.dependency.version' for org.springframework.boot:spring-boot-starter-aop:jar is missing. @ line 52, column 21`，
仅 aop 一条出错；本地 Windows（同 Maven 3.9.14、同 pom、干净 .m2）始终 BUILD SUCCESS。

排查结论：提交版 pom、wrapper 版本（3.9.14）、.gitignore 全部核实一致，无法本地复现（WSL 未安装）；
剩余变量为 CI 侧 Linux/JDK vendor/setup-java 缓存。处置：

1. `apps/server/pom.xml` 给 starter-aop 加**显式版本 `<version>${project.parent.version}</version>`**
   （跟随父 POM 自动同步，模式与同文件 configuration-processor 一致）——模型构建阶段不再依赖 BOM 查表，失败模式直接消除；
2. `server-ci.yml` 增加 **Diagnose / Diagnose on failure** 两步：打印 pom md5 + 关键行（cat -A 暴露不可见字符）、
   Maven 版本、以及 `~/.m2` 里 spring-boot-dependencies BOM 是否含 aop 条目——若复发，一眼定位是不是缓存投毒；
3. 若未来再遇类似"CI 与本地不一致"，先怀疑 actions/setup-java 的 maven 缓存：
   Actions 页 → Caches → 删除对应缓存 → 重跑。
