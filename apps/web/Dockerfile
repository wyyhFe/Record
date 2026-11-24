# lifeRecord H5 前端镜像：容器内构建静态产物 + nginx 托管
# nginx.conf 会把 /api 同源反代到 compose 网络里的 server 服务

# ---------- 构建阶段 ----------
FROM node:22.22.1-alpine AS build

WORKDIR /build

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build        # = type-check(vue-tsc) + vite build → dist/

# ---------- 运行阶段 ----------
FROM nginx:1.27-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /build/dist /usr/share/nginx/html

EXPOSE 80
