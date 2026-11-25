# lifeRecord AI 域服务镜像（多阶段构建）
# 阶段一在容器内用 uv 完成 Python 依赖安装——docker compose up --build 无需本地 Python/uv。
# 阶段二只携带运行时依赖 + 源码，镜像保持精简。
#
#   docker build -t liferecord-agent .        （在 apps/agent/ 目录下）
#   或在仓库根目录： docker compose up -d --build agent

# ---------- 构建阶段 ----------
FROM python:3.12-slim AS build

WORKDIR /build

# 先装 uv（ astral 官方镜像内置更快，但 slim 里 pip 装 uv 也足够）
RUN pip install --no-cache-dir uv

# 先拷依赖清单单独装依赖：源码变动时依赖层走缓存，增量构建更快
COPY pyproject.toml uv.lock* ./
RUN uv sync --frozen --no-install-project --no-dev || uv sync --no-install-project --no-dev

# 再拷源码
COPY alembic.ini ./
COPY alembic ./alembic
COPY app ./app

# ---------- 运行阶段 ----------
FROM python:3.12-slim

# 时区，日志和数据库时间一致
ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

WORKDIR /app

# 从构建阶段搬已装好的虚拟环境
COPY --from=build /build/.venv /app/.venv
COPY --from=build /build/alembic.ini /app/alembic.ini
COPY --from=build /build/alembic /app/alembic
COPY --from=build /build/app /app/app

# 用虚拟环境里的解释器/工具，不用激活
ENV PATH="/app/.venv/bin:$PATH"

# 健康检查依赖 curl（compose healthcheck / 容器内探活）
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

EXPOSE 8100

# exec 形式，让 uvicorn 接管 PID 1，正确处理 SIGTERM
ENTRYPOINT ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8100"]
