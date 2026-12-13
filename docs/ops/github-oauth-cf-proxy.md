---
title: GitHub OAuth 回调修复与 CF Worker 反代部署
type: ops
status: Living
owner: ops
summary: GitHub OAuth 登录回调落 localhost / token 交换超时的排查链、已执行变更、剩余步骤与回滚方法。
scope: [apps/server, docs]
repos: [Record]
related: [ssl-nginx-runbook.md]
---

# GitHub OAuth 回调修复 + CF Worker 反代部署记录

> 问题链：GitHub OAuth 登录回调报错 → 回调落 localhost → 服务器直连 github.com 超时。
> 本文记录排查结论、已执行变更、剩余步骤与回滚方法。

---

## 1. 问题与排查链

| 现象                                                       | 根因                                                                                                                             | 状态                             |
| ---------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------- | -------------------------------- |
| `The redirect_uri is not associated with this application` | GitHub App 后台 Callback URL 与应用发起的 redirect_uri 不匹配                                                                    | ✅ 已修（GitHub 后台改回调）     |
| 回调地址是 `localhost` 而不是生产域名                      | 服务器 `.env` 缺 `GITHUB_REDIRECT_URI`，`application.yaml:98` 与 `docker-compose.yml:107` 兜底默认 localhost                     | ✅ 已修（.env 补变量 + `up -d`） |
| 授权页能开、拿到 code，但 token 交换超时                   | **服务器（腾讯云国内机）直连 github.com / api.github.com 网络不通/极慢**——授权跳转走用户浏览器（有代理），token 交换走服务器直连 | 🔧 用 CF Worker 反代解决（见下） |

关键认知：OAuth 前半程（authorize 跳转）是浏览器行为，后半程（access_token 换取 + 用户信息）是**服务器出站请求**——国内服务器卡在后半程。

## 2. 已执行变更清单

### ① GitHub App 后台（github.com/settings/developers）

- 应用 `MyLife`（client_id `Ov23lipiiNRBF3Tjpl5A`，GitHub App 类型，Ov23li 前缀）
- Redirect URIs 添加：`https://recordlife.top/api/auth/github/callback`
- （建议）再添加 `http://localhost:18080/api/auth/github/callback`，本地开发用，最多可加 10 条

### ② 服务器 `.env`（docker-compose.yml 同目录）

```bash
GITHUB_CLIENT_ID=Ov23lipiiNRBF3Tjpl5A
GITHUB_CLIENT_SECRET=<secret>
GITHUB_REDIRECT_URI=https://recordlife.top/api/auth/github/callback
OAUTH_FRONTEND_CALLBACK_URL=https://recordlife.top/auth/callback   # 登录成功后回跳前端，缺了会落 localhost
```

生效方式：`docker compose up -d server`（⚠️ restart 不重读 .env，必须 up -d 重建）。
验证：`docker compose exec server printenv GITHUB_REDIRECT_URI`

### ③ DNS 迁移（DNSPod → Cloudflare）

- 原 NS：`mustang/ginger.dnspod.net`
- 现 NS：`macy/reese.ns.cloudflare.com`（CF 面板状态 Active）
- 迁移前已核对 A/WWW 等记录在 CF 面板齐全

### ④ Cloudflare Worker（gh-proxy）

- Workers & Pages → Create Worker → 名 `gh-proxy`
- 代码（纯透传反代，无存储无改写）：

```js
export default {
  async fetch(request) {
    const url = new URL(request.url);
    url.hostname = url.hostname.startsWith('ghapi.') ? 'api.github.com' : 'github.com';
    return fetch(new Request(url, request));
  },
};
```

## 3. 剩余步骤

1. **绑自定义域**（Worker → Settings → Domains & Routes → Add Custom Domain）：
   - `gh.recordlife.top` → 反代 github.com
   - `ghapi.recordlife.top` → 反代 api.github.com
2. **服务器验证**：
   ```bash
   curl -m 8 -sS -o /dev/null -w '%{http_code}\n' \
     https://gh.recordlife.top/login/oauth/access_token -d 'client_id=test'
   # 预期 400/401（GitHub 拒绝假参数）而非超时
   ```
3. **Java 参数化**（待实施）：`GithubOAuthProvider` 的 `TOKEN_URL`/`USER_URL` 是硬编码常量，改为配置项（默认官方域名，本地不受影响）：
   - `application.yaml`：`app.oauth.github.token-url` / `user-url`，env 注入
   - 服务器 `.env`：`GITHUB_TOKEN_URL=https://gh.recordlife.top/login/oauth/access_token`、`GITHUB_USER_URL=https://ghapi.recordlife.top/user`
4. **端到端验证**：登录页点 GitHub 登录 → 授权 → 回跳 → 登录成功进入 `/auth/callback`。

## 4. 回滚方法

| 变更    | 回滚                                                         |
| ------- | ------------------------------------------------------------ |
| NS 迁移 | 腾讯云域名管理把 NS 改回 dnspod（先确保 DNSPod 记录仍在）    |
| Worker  | CF 控制台删除 Worker；`.env` 移除对应 URL 配置即可回官方直连 |
| .env    | 删除新增行 + `docker compose up -d server`                   |

## 5. 安全说明

- Worker 仅做 HTTPS 透传（改 hostname），不存储、不改写任何内容；token 交换全程 TLS 加密。
- client_secret 只出现在服务器 ↔ GitHub(经 CF) 的加密通道中，不经过前端。
- 若日后不再需要反代：`.env` 删掉两个 URL 配置即回退官方域名（Java 默认值）。
