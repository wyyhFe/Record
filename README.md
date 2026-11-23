<div align="center">

# 🌱 生活记录 LifeRecord

**单仓四端的个人生活记录系统 —— 记账、日历、日记、纪念日、知识库、AI 助手**

Spring Boot 后端 · Vue3 H5 · 管理后台 · Electron 桌面端

[English](./README.en.md) · [快速开始](#-快速开始) · [自动化](#-自动化cicd) · [部署](#-部署生产) · [配置](#-配置)

<!-- 建仓后把 Regret_wyh/lifeRecord 替换为你的实际 owner/repo -->

[![Server CI](https://github.com/Regret_wyh/lifeRecord/actions/workflows/server-ci.yml/badge.svg)](https://github.com/Regret_wyh/lifeRecord/actions/workflows/server-ci.yml)
[![Web CI](https://github.com/Regret_wyh/lifeRecord/actions/workflows/web-ci.yml/badge.svg)](https://github.com/Regret_wyh/lifeRecord/actions/workflows/web-ci.yml)
[![Admin CI](https://github.com/Regret_wyh/lifeRecord/actions/workflows/admin-ci.yml/badge.svg)](https://github.com/Regret_wyh/lifeRecord/actions/workflows/admin-ci.yml)
[![Desktop CI](https://github.com/Regret_wyh/lifeRecord/actions/workflows/desktop-ci.yml/badge.svg)](https://github.com/Regret_wyh/lifeRecord/actions/workflows/desktop-ci.yml)
[![Docker Image](https://github.com/Regret_wyh/lifeRecord/actions/workflows/docker-image.yml/badge.svg)](https://github.com/Regret_wyh/lifeRecord/actions/workflows/docker-image.yml)

</div>

## 📖 项目简介

lifeRecord 是一套围绕「记录生活」的个人系统，采用 **单一 monorepo（单主干）** 组织：

- 四端同仓（server / web / admin / desktop），一次 commit 可同时改前后端，无需跨仓同步；
- CI 按 `apps/<端>` 路径过滤，改哪端只跑哪端的流水线；
- 全套自动化开箱即用：CI / Docker 镜像 / 语义化发版 / 依赖升级 PR。

## 🗂 仓库结构

| 目录                | 内容                                    | 技术栈                                                           |
| ------------------- | --------------------------------------- | ---------------------------------------------------------------- |
| `apps/server`       | 后端 API（artifactId `record`，单模块） | Java 21 · Spring Boot 3.5.3 · MySQL · Redis · Milvus · Maven     |
| `apps/web`          | H5 用户端                               | Vue 3.5 · Vite 7 · Vant 4 · TypeScript · npm                     |
| `apps/admin`        | 管理后台（vue-pure-admin）              | Vue 3 · Element Plus · pnpm                                      |
| `apps/desktop`      | PC 桌面端                               | Electron 35 · electron-vite 6 · Element Plus · Tailwind v4 · npm |
| `docs/apifox`       | 接口文档                                | —                                                                |
| `.github/workflows` | 6 条 GitHub Actions 流水线              | —                                                                |

## 🚀 快速开始

### 本地开发

| 端       | 目录           | 环境                     | 命令                                                      |
| -------- | -------------- | ------------------------ | --------------------------------------------------------- |
| 后端     | `apps/server`  | JDK 21，MySQL/Redis 就绪 | `./mvnw spring-boot:run`（Windows `mvnw.cmd`）            |
| H5       | `apps/web`     | Node ≥ 22.12             | `npm ci && npm run dev`（`/api` 代理到 `127.0.0.1:8080`） |
| 管理后台 | `apps/admin`   | Node ≥ 22.12 · pnpm      | `pnpm install && pnpm dev`                                |
| 桌面端   | `apps/desktop` | Node ≥ 22.12             | `npm ci && npm run dev`（Electron）                       |

### 本地基础设施一键起（MySQL / Redis）

前后端本身是**直接启动**的（server 用 Maven、前端用 npm/pnpm dev）；这套 compose 只负责把本地 MySQL / Redis 跑起来：

```bash
cp .env.example .env    # 填好两个密码
docker compose up -d    # mysql:3306 + redis:6379，数据持久化在 named volume
```

后端切到这套本地库（默认 dev/local 配置连的是远程服务器，启动时覆盖环境变量即可）：

```bash
DB_URL='jdbc:mysql://127.0.0.1:3306/recordlife?useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true' \
SPRING_DATASOURCE_USERNAME=root \
SPRING_DATASOURCE_PASSWORD=<MYSQL_ROOT_PASSWORD> \
SPRING_DATA_REDIS_HOST=127.0.0.1 \
REDIS_PASSWORD=<REDIS_PASSWORD> \
./mvnw spring-boot:run
```

Milvus（AI 知识库向量库）单独一套：`apps/server/docker-compose.dev.yml`。

## ⚙️ 自动化（CI/CD）

> 提交规范：**gitmoji + Conventional Commits**，husky 在根目录统一管理。
> `git commit` 时自动校验信息格式（commitlint）并对暂存文件跑 lint-staged。

提交格式示例：

```text
✨ feat(bill): 新增账单导出 Excel     → minor 版本
🐛 fix(server): 修复登录超时          → patch 版本
💥 feat!: 接口不兼容变更              → major 版本
📝 docs: 更新 README                 → 不发版
🔨 build(ci): 调整流水线              → 不发版
```

### 流水线一览（`.github/workflows/`）

| Workflow           | 触发                           | 内容                                                                                                                       |
| ------------------ | ------------------------------ | -------------------------------------------------------------------------------------------------------------------------- |
| `server-ci.yml`    | push/PR 影响 `apps/server/**`  | Maven `verify`（单元测试无需数据库）                                                                                       |
| `web-ci.yml`       | push/PR 影响 `apps/web/**`     | `npm ci` + type-check + build                                                                                              |
| `admin-ci.yml`     | push/PR 影响 `apps/admin/**`   | pnpm 安装 + typecheck + build                                                                                              |
| `desktop-ci.yml`   | push/PR 影响 `apps/desktop/**` | `npm ci` + typecheck + electron-vite build                                                                                 |
| `docker-image.yml` | push main（忽略 md/docs）      | 构建后端镜像并推到 **GHCR**，tag：`latest` + `sha-xxxxxxx`                                                                 |
| `release.yml`      | push main                      | **semantic-release 自动发版**：按 gitmoji 规则算版本、打 tag、发 GitHub Release、更新 CHANGELOG 并自动开 CHANGELOG 合入 PR |

### 自动发版规则（`.releaserc.json`）

| 提交 emoji                                         | 版本             |
| -------------------------------------------------- | ---------------- |
| 💥 `:boom:`                                        | major（x+1.0.0） |
| ✨ `:sparkles:`                                    | minor（x.y+1.0） |
| 🐛 🚑 🔒 ⚡ 🎨 ♻️ 🔧 💄 🌐 ✏️ 🥅 ♿ 👶 💬 👽 🔥 ⏪ | patch（x.y.z+1） |
| 📝 `:memo:` docs / 🔨 `:hammer:` build / CI        | 不发版           |

首个 release：合入第一条含 ✨ 的提交后自动产出 **v1.0.0**。

### 自动 PR（Dependabot）

`.github/dependabot.yml` 每周检查：GitHub Actions、根工具链、web、desktop、admin（pnpm）、server（Maven）的依赖升级，同生态分组合并为一条 PR，保持收件箱干净。

## 📦 部署（生产）

### 后端

- **镜像部署（可选）**：`docker-image.yml` 自动构建并推送 GHCR 镜像 `ghcr.io/<owner>/<repo>:latest`，服务器 `docker pull` 即用；
- **原有脚本**：`apps/server/scripts/deploy-backend-docker.bat`（本地打包 → scp → 远端 `docker compose up -d --no-deps --build --force-recreate`），已带 **actuator 健康探活**（6 次×10s，失败自动打印容器日志并退出非 0）；
- 健康检查地址：`http://<host>:8080/api/actuator/health`（context-path 为 `/api`）。

### 前端（web / admin）

构建产物为静态文件（`apps/web/dist`、`apps/admin/dist`），由 nginx 托管并将 `/api` 同源反代到后端 8080（`.env.production` 已按 `recordlife.top` 同源方案配置）。

### 桌面端

`apps/desktop` 内 `npm run dist:win` 产出 Windows NSIS 安装包（CI 暂只校验构建，不产出安装包）。

## 🔧 配置

| 环境变量                                          | 用途                       | 默认                         |
| ------------------------------------------------- | -------------------------- | ---------------------------- |
| `SPRING_DATASOURCE_URL` / `USERNAME` / `PASSWORD` | MySQL 连接                 | 见 `application-prod.yaml`   |
| `SPRING_DATA_REDIS_HOST` / `REDIS_PASSWORD`       | Redis 连接                 | localhost / 必填             |
| `APP_JWT_SECRET`                                  | JWT 签名密钥               | 内置弱默认值（**生产必改**） |
| `MYSQL_ROOT_PASSWORD`                             | compose 内 MySQL root 密码 | —                            |

## 🔒 安全须知

1. 仓库内配置文件（`application-prod.yaml`、`application-dev.yaml`）含**明文生产数据库密码**——**请尽快在生产 MySQL 上轮换**，并改用环境变量注入；
2. `.env`（compose 密钥）已被 `.gitignore` 排除，模板见 `.env.example`；
3. `main` 分支建议开启 GitHub 分支保护（要求 PR + 通过 CI 后合并）。

## 📄 License

个人项目，未设开源协议。
