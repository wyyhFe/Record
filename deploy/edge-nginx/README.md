# 边缘 nginx（统一入口）

全站唯一对外暴露 **80/443** 的组件：域名路由 + TLS 证书 + 按路径分发。
配置已版本化进仓库——服务器上不再手工维护 nginx 配置，改配置 = 改仓库文件 + 重建容器。

## 流量结构

```
浏览器 https://<域名>
   │
   ▼
edge-nginx（宿主机 80/443，network_mode: host）
   ├── /api/   → server 容器（127.0.0.1:18080，proxy_buffering off + 300s 超时，SSE 友好）
   ├── /       → web 容器（127.0.0.1:13000，内层 nginx 托管 H5 静态 + 同源 /api 兜底）
   └── /admin/ → admin 容器（127.0.0.1:18848，/admin/ 子路径）
```

## 文件

| 文件                              | 说明                                                                                                                                                                                                       |
| --------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `templates/default.conf.template` | envsubst 模板。容器创建时 `${DOMAIN}`/`${CERT_PATH}`/`${CERT_KEY_PATH}` 被替换为 `.env` 注入值，渲染结果写入容器 `/etc/nginx/conf.d/default.conf`（覆盖镜像自带欢迎页）；`$host` 等 nginx 内置变量不受影响 |

## 启用（域名部署）

edge-nginx 是 compose 的可选 profile（`edge`）——**默认 `docker compose up -d --build` 不会启动它**，本地无域名时零影响：

```bash
# 1. .env 填 DOMAIN / CERT_DIR / CERT_PATH / CERT_KEY_PATH（示例见 .env.example 尾部）
# 2. 若之前手工起过边缘 nginx 容器，先移除以释放 80/443：
docker rm -f <旧边缘容器名>
# 3. 启用：
docker compose --profile edge up -d --build
```

验证：

```bash
curl -I https://<域名>/                  # → 200（H5）
curl -I https://<域名>/admin/            # → 200 / 302（管理后台）
curl    https://<域名>/api/actuator/health   # → {"status":"UP"...}
curl -I http://<域名>/                   # → 301 https
```

## 证书续期

| 方式                     | 做法                                                                                                                                                                                                                      |
| ------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| acme.sh 复制模式（推荐） | `acme.sh --install-cert -d <域名> --fullchain-file <CERT_DIR>/fullchain.pem --key-file <CERT_DIR>/privkey.pem --reloadcmd "cd /www/wwwroot/Record && docker compose --profile edge exec edge-nginx nginx -s reload"`      |
| certbot webroot          | 取消模板中 ACME location 注释 → compose 里给 edge-nginx 加 `- /var/www/certbot:/var/www/certbot:ro` 挂载 → `certbot renew --webroot -w /var/www/certbot && docker compose --profile edge exec edge-nginx nginx -s reload` |
| Let's Encrypt 整目录     | `CERT_DIR` 必须挂 `/etc/letsencrypt` **整目录**（`live/` 是符号链接结构，只挂 live 会断链），`CERT_PATH` 写 `/etc/nginx/certs/live/<域名>/fullchain.pem`                                                                  |

## 日常改动

| 场景                      | 操作                                                                                                     |
| ------------------------- | -------------------------------------------------------------------------------------------------------- |
| 改路由 / 加域名           | 改 `templates/default.conf.template` → `docker compose --profile edge up -d --force-recreate edge-nginx` |
| 改 `.env` 的域名/证书路径 | 同上（envsubst 只在容器创建时执行，`nginx -s reload` 不会重新渲染模板）                                  |
| 证书文件原地更新          | `docker compose --profile edge exec edge-nginx nginx -s reload` 即可                                     |
| 语法校验                  | `docker compose --profile edge exec edge-nginx nginx -t`                                                 |

## 安全

- 私钥只存服务器；默认挂载目录 `deploy/edge-nginx/certs/` 已被 `.gitignore` 排除，**证书/私钥绝不入库**；
- 80/443 是全站唯一直连公网的端口，内层服务（server/web/admin/mysql/redis）仍全部只绑 `127.0.0.1`。
