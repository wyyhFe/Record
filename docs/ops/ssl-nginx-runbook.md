# recordlife.top SSL / Nginx 运维手册

> 最后更新：2026-11-28 · 适用于服务器 `123.207.210.150`（VM-0-5-opencloudos）

## 1. 整体架构

```
浏览器
  │ HTTPS（CF 边缘证书，访客看到）
  ▼
Cloudflare 边缘（DNS 已托管到 CF，橙云 Proxied）
  │ 回源 HTTPS（Full (strict) 模式下校验源站证书）
  ▼
源站 123.207.210.150:443/80
  docker 容器 liferecord-edge-nginx（nginx:1.27-alpine，host 网络模式）
  │ 反代到 127.0.0.1 上发布的各业务容器
  ▼
  ├─ liferecord-web     127.0.0.1:13000 (80)
  ├─ liferecord-admin   127.0.0.1:18848 (80)
  ├─ liferecord-server  127.0.0.1:18080 (8080, Java)
  └─ liferecord-agent   127.0.0.1:18100 (8100, Python)
```

SSL 有两段，缺一不可：

- **浏览器 → CF**：Cloudflare 自动提供，不用管。
- **CF → 源站**：Let's Encrypt 证书（certbot 管理），就是本文档的主角。
- CF SSL/TLS 模式必须为 **Full (strict)**；选 Flexible 会导致 80 端口 301 → https 的无限重定向。

## 2. 证书文件位置

| 路径                                                 | 说明                                        |
| ---------------------------------------------------- | ------------------------------------------- |
| `/etc/letsencrypt/live/recordlife.top/fullchain.pem` | certbot 签发的 fullchain 证书（源）         |
| `/etc/letsencrypt/live/recordlife.top/privkey.pem`   | 配对私钥（源）                              |
| `/www/wwwroot/nginx/ssl/recordlife.top.pem`          | deploy 钩子拷贝的副本（容器挂载的就是这份） |
| `/www/wwwroot/nginx/ssl/recordlife.top.key`          | deploy 钩子拷贝的副本私钥                   |

compose 里的关键环境变量（`/www/wwwroot/Record/.env`）：

```
DOMAIN=recordlife.top
CERT_DIR=/www/wwwroot/nginx/ssl
CERT_PATH=/etc/nginx/certs/recordlife.top.pem
CERT_KEY_PATH=/etc/nginx/certs/recordlife.top.key
```

容器将 `CERT_DIR` 整目录**只读挂载**到 `/etc/nginx/certs`，文件名必须严格是
`recordlife.top.pem` / `recordlife.top.key`——名字对不上容器会启动失败
（报错特征：`cannot load certificate ... no such file`，进入崩溃重启循环 `Restarting (1)`）。

## 3. 自动续签（certbot）

- 证书有效期 90 天；certbot timer 默认每天检查，到期前 30 天自动续签。
- 签发方式：standalone（pre-hook 先停 nginx 容器腾出 80 端口，签完 deploy hook 拷贝文件并拉起容器）。

### 钩子脚本（已配置）

`/etc/letsencrypt/renewal-hooks/pre/stop-nginx.sh`：

```bash
#!/bin/bash
cd /www/wwwroot/Record && docker compose --profile edge stop edge-nginx
```

`/etc/letsencrypt/renewal-hooks/deploy/renew-copy.sh`：

```bash
#!/bin/bash
cp /etc/letsencrypt/live/recordlife.top/fullchain.pem /www/wwwroot/nginx/ssl/recordlife.top.pem
cp /etc/letsencrypt/live/recordlife.top/privkey.pem /www/wwwroot/nginx/ssl/recordlife.top.key
cd /www/wwwroot/Record && docker compose --profile edge start edge-nginx
```

⚠️ 修改钩子后必须 `chmod +x` 对应文件。
⚠️ 如果换了 compose 项目目录、容器名或证书文件名，必须同步改这两个钩子。

### 验证续签链路

```bash
certbot renew --dry-run
# 成功标志末尾出现: Congratulations, all simulated renewals succeeded
# 注意: dry-run 也会真的执行 pre/deploy 钩子（停/启一次容器，几十秒中断）
systemctl list-timers | grep -i certbot   # 确认 timer 存在
```

### 手动立即续签（一般不需要）

```bash
certbot renew --force-renewal
```

## 4. 手动换证书（certbot 不可用时的兜底）

从腾讯云控制台申请免费 DV 证书，下载 Nginx 格式，然后：

```bash
cp recordlife.top_bundle.pem /www/wwwroot/nginx/ssl/recordlife.top.pem
cp recordlife.top.key        /www/wwwroot/nginx/ssl/recordlife.top.key
docker exec liferecord-edge-nginx nginx -t          # 校验（可选）
docker exec liferecord-edge-nginx nginx -s reload   # 平滑重载
# reload 不生效就重启容器: docker restart liferecord-edge-nginx
```

要点：

- pem 必须是 **fullchain**（叶子证书+中间证书拼接），不是单独的域名证书。
- pem 和 key 必须是**同一次签发**的配对文件。
- 私钥权限 `chmod 600`。

## 5. 排障清单（按这个顺序查）

```bash
# 1) 容器活着吗（Restarting = 崩溃循环，多半是证书文件名/内容问题）
docker ps -a | grep edge-nginx
docker logs --tail 30 liferecord-edge-nginx

# 2) 端口在监听吗
ss -tlnp | grep -E ":443|:80"

# 3) 源站自身通吗
curl -sS -o /dev/null -w "status=%{http_code}\n" https://recordlife.top/

# 4) 证书是哪张、什么时候过期
echo | openssl s_client -connect recordlife.top:443 -servername recordlife.top 2>/dev/null \
  | openssl x509 -noout -subject -issuer -dates

# 5) 防火墙
firewall-cmd --list-all 2>/dev/null || iptables -L INPUT -n | head -20

# 6) CF 回源 521 = CF 连不上源站 → 查 1/2/5 + 腾讯云安全组是否放行 80/443 (0.0.0.0/0)
# 7) CF 面板确认: DNS 记录 A→123.207.210.150 橙云; SSL/TLS 模式 = Full (strict)
```

### 常见故障对照

| 现象                                                                        | 根因                                     | 处置                                                      |
| --------------------------------------------------------------------------- | ---------------------------------------- | --------------------------------------------------------- |
| 容器 `Restarting (1)` 循环，日志 `cannot load certificate ... no such file` | 证书文件名与 `CERT_PATH` 不符            | 按 §2 命名放入 `recordlife.top.pem/key` 后 `docker start` |
| 浏览器报证书过期 / `SEC_E_CERT_EXPIRED`                                     | 未续签                                   | §3 手动续签或 §4 手动换                                   |
| CF 返回 521                                                                 | 回源连不上（容器挂/端口没监听/安全组关） | §5 排障 1/2/5                                             |
| 无限重定向                                                                  | CF SSL 模式为 Flexible                   | CF 面板改 Full (strict)                                   |
| 服务器上 curl 通、外网不通                                                  | DNS 缓存/CF 配置/安全组                  | `nslookup recordlife.top 8.8.8.8` 看 IP 是否 CF 的        |

## 6. 验证命令速查

```bash
# Linux 服务器上
curl -sS -o /dev/null -w "status=%{http_code}\n" https://recordlife.top/

# Windows 本机
curl.exe -sS -o NUL -w "status=%{http_code}\n" https://recordlife.top/
```

正常返回 `status=200`。经 CF 后偶尔 521/52x 按上表处理。

## 7. 历史事件记录

- **2026-11-27**：TrustAsia 证书（2026-07-29 签发，2026-10-27 到期）过期一个月未察觉，全站 HTTPS 无法访问。诊断确认服务器本身健康，仅证书过期。
- **2026-11-28**：用 certbot standalone 签发 Let's Encrypt 证书（有效期至 2027-02-26），拷入 `/www/wwwroot/nginx/ssl/`，容器恢复；配置 pre/deploy 续签钩子，`certbot renew --dry-run` 全链路验证通过。域名 DNS 同日接入 Cloudflare（橙云代理）。
