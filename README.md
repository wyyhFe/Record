<div align="center">

# 🌱 生活记录 LifeRecord

**单仓四端的个人生活记录系统 —— 日历、日记、打卡、纪念日、知识库、AI 助手**

Spring Boot 后端 · FastAPI AI 域服务 · Vue3 H5 · 管理后台

[English](./README.en.md) · [快速开始](#-快速开始) · [自动化](#-自动化cicd) · [部署](#-部署生产) · [配置](#-配置)

<!-- badges 下方即流水线状态，push 后自动亮起 -->

[![Server CI](https://github.com/wyyhFe/Record/actions/workflows/server-ci.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/server-ci.yml)
[![Web CI](https://github.com/wyyhFe/Record/actions/workflows/web-ci.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/web-ci.yml)
[![Admin CI](https://github.com/wyyhFe/Record/actions/workflows/admin-ci.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/admin-ci.yml)
[![Docker Image](https://github.com/wyyhFe/Record/actions/workflows/docker-image.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/docker-image.yml)

</div>

## 📖 项目简介

lifeRecord 是一套围绕「记录生活」的个人系统，采用 **单一 monorepo（单主干）** 组织：

- 四端同仓（server / agent / web / admin），一次 commit 可同时改前后端，无需跨仓同步；
- CI 按 `apps/<端>` 路径过滤，改哪端只跑哪端的流水线；
- 全套自动化开箱即用：CI / Docker 镜像 / 语义化发版 / 依赖升级 PR。

**核心功能**：日记（私密/公开、标签、图片、位置、天气/心情、评论点赞）、打卡（任务/日历/记录/补卡/勋章）、纪念日、那年今日、足迹地图、知识库 + RAG、AI 助手、生活周报/月报、极简公开日记流。

**文档入口**：

- 产品定位与边界：[`docs/specs/product-direction.md`](./docs/specs/product-direction.md)
- 项目沿革与重构记录：[`docs/reference/project-history.md`](./docs/reference/project-history.md)
- 发布日志（自动生成）：[`CHANGELOG.md`](./CHANGELOG.md)

## 🗂 仓库结构

| 目录                | 内容                                         | 技术栈                                                  | 详情                                                                  |
| ------------------- | -------------------------------------------- | ------------------------------------------------------- | --------------------------------------------------------------------- |
| `apps/server`       | 业务后端 API（artifactId `record`，单模块）  | Java 21 · Spring Boot 3.5.3 · MySQL · Redis · Maven     | [README](./apps/server/README.md) · [AGENTS](./apps/server/AGENTS.md) |
| `apps/agent`        | AI 域服务（聊天/润写/生活周报/RAG/Provider） | Python 3.12 · FastAPI · SQLAlchemy · LangGraph · Milvus | [README](./apps/agent/README.md) · [AGENTS](./apps/agent/AGENTS.md)   |
| `apps/web`          | H5 用户端                                    | Vue 3.5 · Vite 7 · Vant 4 · TypeScript · npm            | [README](./apps/web/README.md) · [AGENTS](./apps/web/AGENTS.md)       |
| `apps/admin`        | 管理台 + C 端双形态（vue-pure-admin 定制）   | Vue 3 · Element Plus · pnpm                             | [README](./apps/admin/README.md) · [AGENTS](./apps/admin/AGENTS.md)   |
| `docs/`             | 文档中心（规范/教程/运维/规划/沿革）         | —                                                       | [README](./docs/README.md)                                            |
| `.github/workflows` | 6 条 GitHub Actions 流水线                   | —                                                       | —                                                                     |

> **域分割**：AI 全归 `agent`（拥有 `ai_*` / `knowledge_*` 表，alembic 迁移），业务全归 `server`（Flyway 迁移）。同一 MySQL 实例，但每张表只有一个写入方；agent 需写业务表时调 server 的 internal 接口。

## 🚀 快速开始

### 本地开发

| 端       | 目录          | 环境                                             | 命令                                                                     |
| -------- | ------------- | ------------------------------------------------ | ------------------------------------------------------------------------ |
| 后端     | `apps/server` | JDK 21，MySQL/Redis 就绪                         | `./mvnw spring-boot:run`（Windows `mvnw.cmd`）                           |
| AI 域    | `apps/agent`  | Python ≥ 3.12 · [uv](https://docs.astral.sh/uv/) | `uv sync --dev && uv run uvicorn app.main:app --reload`（`/agent` 前缀） |
| H5       | `apps/web`    | Node ≥ 22.22                                     | `npm ci && npm run dev`（`/api` 代理到 `127.0.0.1:18080`）               |
| 管理后台 | `apps/admin`  | Node ≥ 22.22 · pnpm                              | `pnpm install && pnpm dev`                                               |

> 后端本地配置：`apps/server/application-dev.yaml` 是可提交的模板；真实数据库/Redis/OAuth/OSS 值放 `apps/server/application-local.yaml`（已 gitignore，首次从 `application-local.example.yaml` 复制）。

### Docker Compose 一键全栈（推荐）

一条命令拉起 MySQL + Redis + 后端 + AI 域服务 + H5 + 管理后台——前端镜像直接由各端 Dockerfile 构建，后端/agent 为多阶段构建（容器内完成编译），无需本地 JDK/Maven/Python：

```bash
cp .env.example .env    # 填好 3 个必填项（MySQL/Redis 密码 + JWT 密钥），第三方密钥按需补
docker compose up -d --build
```

| 入口      | 地址                                       |
| --------- | ------------------------------------------ |
| H5        | http://localhost:13000                     |
| 管理后台  | http://localhost:18848/admin/              |
| 后端健康  | http://localhost:18080/api/actuator/health |
| AI 域健康 | http://localhost:18100/agent/health        |

- 端口只监听 `127.0.0.1`，不对局域网暴露；web / admin 的 nginx 会把 `/api` 反代到后端容器、`/agent` 反代到 AI 域容器；
- 数据持久化在 named volume（`mysql-data` / `redis-data` / `server-logs` / `server-data`）；
- 前后端**本地开发直启**时只起基础设施：`docker compose up -d mysql redis`，然后后端/agent 覆盖数据源变量（见下）；
- Milvus（AI 知识库向量库，可选）单独一套：`apps/server/docker-compose.dev.yml`，起来后在 `.env` 设 `APP_AI_VECTOR_ENABLED=true`。

### 域名 / HTTPS（可选 edge profile）

对外提供域名 + HTTPS 时启用**边缘 nginx**（全站唯一对外入口，80/443；路由/证书配置已版本化在 [`deploy/edge-nginx/`](./deploy/edge-nginx)）：

```bash
# .env 配置 DOMAIN 与证书路径（.env.example 尾部有示例），然后：
docker compose --profile edge up -d --build
```

流量结构：`https://<域名>` → edge-nginx（80/443，`/api/` 直达后端容器、`/agent/` 直达 AI 域容器、`/` 进 H5、`/admin/` 进管理后台）。
默认 `docker compose up -d --build` 不含该服务，本地开发零影响；证书续期与改动方式见 [deploy/edge-nginx/README.md](./deploy/edge-nginx/README.md)。

后端直启时切到这套本地库（默认 dev/local 配置连的是远程服务器，启动时覆盖环境变量即可）：

```bash
DB_URL='jdbc:mysql://127.0.0.1:3306/recordlife?useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true' \
SPRING_DATASOURCE_USERNAME=root \
SPRING_DATASOURCE_PASSWORD=<MYSQL_ROOT_PASSWORD> \
SPRING_DATA_REDIS_HOST=127.0.0.1 \
REDIS_PASSWORD=<REDIS_PASSWORD> \
./mvnw spring-boot:run
```

## ⚙️ 自动化（CI/CD）

> 提交规范：**gitmoji + Conventional Commits**，husky 在根目录统一管理。
> `git commit` 时自动校验信息格式（commitlint）并对暂存文件跑 lint-staged。

提交格式示例：

```text
✨ feat(diary): 新增日记导出 Excel     → minor 版本
🐛 fix(server): 修复登录超时          → patch 版本
💥 feat!: 接口不兼容变更              → major 版本
📝 docs: 更新 README                 → 不发版
🔨 build(ci): 调整流水线              → 不发版
```

### 流水线一览（`.github/workflows/`）

| Workflow           | 触发                          | 内容                                                                                                                                                                           |
| ------------------ | ----------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `server-ci.yml`    | push/PR 影响 `apps/server/**` | Maven `verify`（单元测试无需数据库）                                                                                                                                           |
| `agent-ci.yml`     | push/PR 影响 `apps/agent/**`  | uv sync + ruff + mypy + pytest（纯函数单测，无需 DB/Redis/Milvus）                                                                                                             |
| `web-ci.yml`       | push/PR 影响 `apps/web/**`    | `npm ci` + type-check + build                                                                                                                                                  |
| `admin-ci.yml`     | push/PR 影响 `apps/admin/**`  | pnpm 安装 + typecheck + build                                                                                                                                                  |
| `docker-image.yml` | push main（忽略 md/docs）     | 多阶段构建 **后端 + agent** 两个镜像（容器内 Maven 编译 / uv 装依赖）并推到 **GHCR**，tag：`latest` + `sha-xxxxxxx`                                                            |
| `release.yml`      | push 到 main + 手动           | **semantic-release 发版**：按 gitmoji 规则算版本、打 tag、发 GitHub Release、更新 CHANGELOG（一次 push 攒批发一个版本；开发走 `feat/ fix/ chore/` 分支，merge 进 main 时发版） |

### 自动发版规则（`.releaserc.json`）

| 提交 emoji                                         | 版本             |
| -------------------------------------------------- | ---------------- |
| 💥 `:boom:`                                        | major（x+1.0.0） |
| ✨ `:sparkles:`                                    | minor（x.y+1.0） |
| 🐛 🚑 🔒 ⚡ 🎨 ♻️ 🔧 💄 🌐 ✏️ 🥅 ♿ 👶 💬 👽 🔥 ⏪ | patch（x.y.z+1） |
| 📝 `:memo:` docs / 🔨 `:hammer:` build / CI        | 不发版           |

首个 release：合入第一条含 ✨ 的提交后自动产出 **v1.0.0**。

### 自动 PR（Dependabot）

`.github/dependabot.yml` 每周检查：GitHub Actions、根工具链、web、admin（pnpm）、server（Maven）的依赖升级，同生态分组合并为一条 PR，保持收件箱干净。

## 📦 部署（生产）

### 后端

- **compose 部署**：服务器上 clone 本仓 + 配 `.env`，`docker compose up -d --build` 全栈拉起（与快速开始一致）；
- **镜像部署**：`docker-image.yml` 自动构建并推送 GHCR 镜像 `ghcr.io/<owner>/<repo>:latest`，服务器 `docker pull` 即用；
- **原有脚本**：`apps/server/scripts/deploy-backend-docker.bat`（本地 tar 源码 → scp → 远端容器内编译 `docker compose up -d --no-deps --build --force-recreate`），已带 **actuator 健康探活**（6 次×10s，失败自动打印容器日志并退出非 0）；
- 健康检查地址：`http://<host>:18080/api/actuator/health`（context-path 为 `/api`；容器内仍是 8080，宿主映射 18080）。

### 前端（web / admin）

- **compose 部署时无需关心**：web / admin 镜像自带 nginx，`/api` 已同源反代到后端容器；
- 域名流量入口由**边缘 nginx** 统一承接（`/api/` 直达后端容器、`/` 进 H5、`/admin/` 进管理后台），配置版本化在 `deploy/edge-nginx/`，服务器上无需手工维护 nginx 配置；
- 手工部署：构建产物为静态文件（`apps/web/dist`、`apps/admin/dist`），由 nginx 托管并将 `/api` 同源反代到后端（宿主 18080 / 容器内 8080）（`.env.production` 已按 `recordlife.top` 同源方案配置；admin 产物以 `/admin/` 为 base，参考 `apps/admin/nginx.conf`）。

## 🔧 配置

| 环境变量                                          | 用途                       | 默认                         |
| ------------------------------------------------- | -------------------------- | ---------------------------- |
| `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` | MySQL 连接                 | 见 `application-prod.yaml`   |
| `SPRING_DATA_REDIS_HOST` / `REDIS_PASSWORD`       | Redis 连接                 | localhost / 必填             |
| `APP_JWT_SECRET`                                  | JWT 签名密钥               | 内置弱默认值（**生产必改**） |
| `MYSQL_ROOT_PASSWORD`                             | compose 内 MySQL root 密码 | —                            |

## 🔒 安全须知

1. 生产数据库密码、Redis 密码、JWT 密钥、AI Provider KEK、INTERNAL_TOKEN 全部通过环境变量注入（见 `.env.example`），仓库内不保存生产明文；
2. `application-dev.yaml` 可能含本地调试凭据，已按 skip-worktree 管理，**永不提交**；
3. `.env`（compose 密钥）已被 `.gitignore` 排除，模板见 `.env.example`；
4. `main` 分支建议开启 GitHub 分支保护（要求 PR + 通过 CI 后合并）。

## 📄 License

个人项目，未设开源协议。
