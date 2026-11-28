<div align="center">

# 🌱 LifeRecord

**A three-end personal life-recording system in a single monorepo — bills, calendar, diary, memorial days, knowledge base, AI assistant**

Spring Boot backend · Vue3 H5 · Admin console

[简体中文](./README.md) · [Quick Start](#-quick-start) · [Automation](#-automation-cicd) · [Deployment](#-deployment)

[![Server CI](https://github.com/wyyhFe/Record/actions/workflows/server-ci.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/server-ci.yml)
[![Web CI](https://github.com/wyyhFe/Record/actions/workflows/web-ci.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/web-ci.yml)
[![Admin CI](https://github.com/wyyhFe/Record/actions/workflows/admin-ci.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/admin-ci.yml)
[![Docker Image](https://github.com/wyyhFe/Record/actions/workflows/docker-image.yml/badge.svg)](https://github.com/wyyhFe/Record/actions/workflows/docker-image.yml)

</div>

## 📖 About

LifeRecord is a personal life-recording system organized as a **single monorepo**:

- Three ends in one repository (server / web / admin) — one commit can touch frontend and backend together, no cross-repo sync;
- CI pipelines filter by `apps/<end>` paths, so only the affected end is built;
- Full automation out of the box: CI / Docker image / semantic release / dependency-update PRs.

## 🗂 Repository Layout

| Directory           | Content                                    | Stack                                                | Details                                                               |
| ------------------- | ------------------------------------------ | ---------------------------------------------------- | --------------------------------------------------------------------- |
| `apps/server`       | Backend API (single Maven module `record`) | Java 21 · Spring Boot 3.5.3 · MySQL · Redis · Milvus | [README](./apps/server/README.md) · [AGENTS](./apps/server/AGENTS.md) |
| `apps/agent`        | AI domain service (chat/rewrite/bill RAG)  | Python 3.12 · FastAPI · LangGraph · Milvus           | [README](./apps/agent/README.md) · [AGENTS](./apps/agent/AGENTS.md)   |
| `apps/web`          | H5 user app                                | Vue 3.5 · Vite 7 · Vant 4 · npm                      | [README](./apps/web/README.md) · [AGENTS](./apps/web/AGENTS.md)       |
| `apps/admin`        | Admin console (vue-pure-admin)             | Vue 3 · Element Plus · pnpm                          | [README](./apps/admin/README.md) · [AGENTS](./apps/admin/AGENTS.md)   |
| `docs/`             | Docs hub (conventions/guides/ops/specs)    | —                                                    | [README](./docs/README.md)                                            |
| `docs/apifox`       | API docs (local export, not committed)     | —                                                    | —                                                                     |
| `.github/workflows` | 5 GitHub Actions pipelines                 | —                                                    | —                                                                     |

## 🚀 Quick Start

### Local Development

| End     | Directory     | Requirements        | Command                                                       |
| ------- | ------------- | ------------------- | ------------------------------------------------------------- |
| Backend | `apps/server` | JDK 21, MySQL/Redis | `./mvnw spring-boot:run`                                      |
| H5      | `apps/web`    | Node ≥ 22.22        | `npm ci && npm run dev` (`/api` proxied to `127.0.0.1:18080`) |
| Admin   | `apps/admin`  | Node ≥ 22.22 · pnpm | `pnpm install && pnpm dev`                                    |

### Full Stack with Docker Compose (Recommended)

One command brings up MySQL + Redis + backend + H5 + admin — frontend images are built directly from each app's Dockerfile, and the backend uses a multi-stage build (Maven runs inside the container, no local JDK/Maven needed):

```bash
cp .env.example .env    # fill in the 3 required values (MySQL/Redis passwords + JWT secret), optional third-party keys as needed
docker compose up -d --build
```

| Entry   | URL                                        |
| ------- | ------------------------------------------ |
| H5      | http://localhost:13000                     |
| Admin   | http://localhost:18848/admin/              |
| Backend | http://localhost:18080/api/actuator/health |

- Ports bind to `127.0.0.1` only; the web/admin nginx reverse-proxies `/api` to the backend container;
- Data persists in named volumes (`mysql-data` / `redis-data` / `server-logs` / `server-data`);
- For local development, start only the infra: `docker compose up -d mysql redis` and point the backend at it (see below);
- Milvus (AI vector store, optional) has its own stack: `apps/server/docker-compose.dev.yml`, then set `APP_AI_VECTOR_ENABLED=true` in `.env`.

### Domain / HTTPS (optional edge profile)

To serve a domain over HTTPS, enable the **edge nginx** — the single public entrypoint (ports 80/443) with routes and certificates versioned in [`deploy/edge-nginx/`](./deploy/edge-nginx):

```bash
# set DOMAIN and certificate paths in .env (see the tail of .env.example), then:
docker compose --profile edge up -d --build
```

Traffic flow: `https://<domain>` → edge nginx (80/443; `/api/` straight to the backend container, `/` to the H5 app, `/admin/` to the admin console). The default `docker compose up -d --build` does not include this service; see [deploy/edge-nginx/README.md](./deploy/edge-nginx/README.md) for certificate renewal and day-to-day changes.

Point the backend to this local stack (dev/local configs default to the remote server; override env vars when starting):

```bash
DB_URL='jdbc:mysql://127.0.0.1:3306/recordlife?useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true' \
SPRING_DATASOURCE_USERNAME=root \
SPRING_DATASOURCE_PASSWORD=<MYSQL_ROOT_PASSWORD> \
SPRING_DATA_REDIS_HOST=127.0.0.1 \
REDIS_PASSWORD=<REDIS_PASSWORD> \
./mvnw spring-boot:run
```

Milvus (AI vector store) has its own stack: `apps/server/docker-compose.dev.yml`.

## ⚙️ Automation (CI/CD)> Commit style: **gitmoji + Conventional Commits**, husky hooks managed at the repo root.

> Every commit is validated by commitlint and lint-staged runs on staged files.

```text
✨ feat(bill): export bills to Excel   → minor release
🐛 fix(server): fix login timeout      → patch release
💥 feat!: breaking change              → major release
📝 docs: update README                 → no release
🔨 build(ci): adjust pipelines         → no release
```

### Pipelines (`.github/workflows/`)

| Workflow           | Trigger                           | What it does                                                                                                                                                                         |
| ------------------ | --------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `server-ci.yml`    | push/PR touching `apps/server/**` | Maven `verify` (unit tests need no database)                                                                                                                                         |
| `web-ci.yml`       | push/PR touching `apps/web/**`    | `npm ci` + type-check + build                                                                                                                                                        |
| `admin-ci.yml`     | push/PR touching `apps/admin/**`  | pnpm install + typecheck + build                                                                                                                                                     |
| `docker-image.yml` | push main (md/docs ignored)       | Build backend image (multi-stage, Maven in-container) → **GHCR**, tags `latest` + `sha-xxxxxxx`                                                                                      |
| `release.yml`      | push to main + manual             | **semantic-release**: gitmoji-driven version, tag, GitHub Release, CHANGELOG (one push ships one release; develop on `feat/ fix/ chore/` branches, release happens on merge to main) |

### Release Rules (`.releaserc.json`)

| Commit emoji                                       | Version    |
| -------------------------------------------------- | ---------- |
| 💥 `:boom:`                                        | major      |
| ✨ `:sparkles:`                                    | minor      |
| 🐛 🚑 🔒 ⚡ 🎨 ♻️ 🔧 💄 🌐 ✏️ 🥅 ♿ 👶 💬 👽 🔥 ⏪ | patch      |
| 📝 docs / 🔨 build / CI                            | no release |

The first release (**v1.0.0**) is cut from the first commit containing ✨.

### Automatic PRs (Dependabot)

Weekly checks for: GitHub Actions, root toolchain, web, admin (pnpm), server (Maven). Updates are grouped per ecosystem into single PRs.

## 📦 Deployment

- **Full stack**: clone the repo on the server + create `.env`, then `docker compose up -d --build` (same as Quick Start);
- **Backend image**: `docker-image.yml` pushes `ghcr.io/<owner>/<repo>:latest` — `docker pull` on the server as an alternative;
- **Backend script**: `apps/server/scripts/deploy-backend-docker.bat` (tar source → scp → remote in-container build, with **actuator health probe**, 6 retries × 10s);
- **Frontend (web / admin)**: compose images ship their own nginx (with `/api` reverse proxy); public traffic goes through the **edge nginx** (`/api/` to the backend container, `/` to H5, `/admin/` to admin), versioned in `deploy/edge-nginx/` — no hand-maintained nginx config on the server;
- For manual deployment serve `dist/` with nginx, same-origin `/api` (admin output is based at `/admin/`, see `apps/admin/nginx.conf`).

## 🔒 Security Notes

1. Config files in the repo (`application-prod.yaml`, `application-dev.yaml`) contain a **plaintext production database password** — rotate it on the production MySQL as soon as possible and switch to environment-variable injection;
2. `.env` is git-ignored (template: `.env.example`);
3. Enable branch protection on `main` (require PR + passing CI).

## 📄 License

Personal project, no license yet.
