# lifeRecord 管理后台镜像（vue-pure-admin 静态产物 + nginx 托管）
# 构建产物以 /admin/ 为 base（.env.production：VITE_PUBLIC_PATH=/admin/），
# nginx 按 /admin/ 子路径服务；/api 同源反代到 compose 网络里的 server

# ---------- 构建阶段 ----------
FROM node:22-alpine AS build

WORKDIR /build

# admin 是 pnpm 项目（preinstall 强制 only-allow pnpm）
RUN npm install -g pnpm@10

COPY package.json pnpm-lock.yaml pnpm-workspace.yaml ./
RUN pnpm install --frozen-lockfile

COPY . .
RUN pnpm build           # = rimraf dist && vite build → dist/

# ---------- 运行阶段 ----------
FROM nginx:1.27-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html

EXPOSE 80
