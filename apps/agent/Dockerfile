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
# PIP_INDEX_URL 可在构建时注入国内镜像（如 https://pypi.tuna.tsinghua.edu.cn/simple），默认官方源
ARG PIP_INDEX_URL=https://pypi.org/simple
RUN pip install --no-cache-dir --index-url "${PIP_INDEX_URL}" uv

# 先拷依赖清单单独装依赖：源码变动时依赖层走缓存，增量构建更快
# 注意：venv 必须放在 /app/.venv —— 运行阶段的最终路径。uv 写入的入口脚本 shebang
# 是绝对路径（如 #!/build/.venv/bin/python），若构建期路径与运行期不同，
# COPY 到运行阶段后 shebang 指向不存在的路径，execve 报 "no such file or directory"。
COPY pyproject.toml uv.lock* ./
# UV_DEFAULT_INDEX 同样可注入国内镜像；uv sync 读 pyproject 依赖
ARG UV_DEFAULT_INDEX=https://pypi.org/simple
# --python /usr/local/bin/python3.12：venv 内 python symlink 与入口脚本 shebang
# 都指向基础镜像解释器，两个阶段均为 python:3.12-slim，运行期存在
RUN UV_PROJECT_ENVIRONMENT=/app/.venv UV_DEFAULT_INDEX="${UV_DEFAULT_INDEX}" \
      uv sync --frozen --no-install-project --no-dev --python /usr/local/bin/python3.12 \
    || UV_PROJECT_ENVIRONMENT=/app/.venv UV_DEFAULT_INDEX="${UV_DEFAULT_INDEX}" \
      uv sync --no-install-project --no-dev --python /usr/local/bin/python3.12

# 自检：uvicorn 存在 + shebang 指向的解释器真实存在（uv 生成的入口脚本 shebang
# 是 venv 内 python 的绝对路径，如 #!/app/.venv/bin/python；运行阶段该路径必须可执行）
RUN head -1 /app/.venv/bin/uvicorn | grep -q '^#!' \
    && SHEBANG="$(head -1 /app/.venv/bin/uvicorn | cut -c3-)" \
    && test -x "$SHEBANG" \
    || (echo 'FATAL: uvicorn missing or bad shebang in /app/.venv' \
        && head -1 /app/.venv/bin/uvicorn && ls -la /app/.venv/bin && exit 1)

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

# 从构建阶段搬已装好的虚拟环境（路径与构建期一致，shebang 不再漂移）
COPY --from=build /app/.venv /app/.venv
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
