# 教程：用 Cloudflare Worker 反代 GitHub API（国内服务器 OAuth 可用化）

> 适用于：国内云服务器（腾讯云/阿里云等）直连 `github.com` / `api.github.com` 超时，导致
> GitHub OAuth 登录在「token 交换」一步卡死。
> 方案：部署一个免费的 Cloudflare Worker 作纯透传反代，绑定自有域名子域，服务器改走该域名。
> 全程约 15 分钟，成本 0 元，不泄露任何密钥。

---

## 0. 原理（30 秒版）

```
GitHub OAuth 登录的两段路：

用户浏览器 ──(访问 github.com 授权页)──▶ GitHub     ← 国内用户一般没问题（本地有代理）
你的服务器 ──(POST /login/oauth/access_token 换 token)──▶ GitHub
                ↑ 国内服务器直连 GitHub 不稳 ← 卡在这

解决后：你的服务器 ──▶ gh.你的域名(CF Worker 反代) ──▶ GitHub   ✅
```

Worker 只做一件事：收到请求 → 把 Host 改成 GitHub → 原样转发 → 原样返回。
全程 HTTPS 加密，client_secret 不经过任何第三方明文。

## 1. 前置条件

- 一个域名（本文以 `recordlife.top` 为例，替换成你自己的）
- 域名可以转入 Cloudflare 托管（免费版要求整域 NS 迁移）
- 服务器上能改 `.env` 并重建容器

## 2. 接入域名到 Cloudflare

1. 注册/登录 https://dash.cloudflare.com （免费套餐即可）
2. **Add a domain** → 输入你的域名 → 选 **Free** 套餐
3. CF 自动扫描现有 DNS 记录——**逐条核对**（根域 A 记录、www、MX/TXT），缺的手动补
   ⚠️ 记录没搬全就切 NS，网站会断
4. CF 给出两个 NS 地址（形如 `xxx.ns.cloudflare.com`），去域名注册商控制台
   （腾讯云：域名管理 → DNS 解析 → 修改 DNS 服务器 → 自定义 DNS）替换原有 NS
5. 等待 CF 面板状态变 **Active**（几分钟到几小时）
   验证：`Resolve-DnsName -Type NS <域名> -Server 8.8.8.8` 应返回 cloudflare.com 的 NS

## 3. 创建 Worker

1. CF 控制台左侧 → **Workers & Pages** → **Create** → **Create Worker**
2. 名字随意（如 `gh-proxy`）→ **Deploy**
3. **Edit code** → 删掉默认代码，粘贴：

```js
export default {
  async fetch(request) {
    const url = new URL(request.url);
    // ghapi.<你的域> → api.github.com，其余 → github.com
    url.hostname = url.hostname.startsWith('ghapi.') ? 'api.github.com' : 'github.com';
    return fetch(new Request(url, request));
  },
};
```

4. **Deploy**

## 4. 绑定自定义域（⚠️ 最多踩坑的一步）

Worker → **Settings** → **Domains & Routes** → **Add**：

- **必须选 `Custom domain`，不要选 `Route`**
- Route **不会自动建 DNS 记录**，绑了也没用（本教程的原始踩坑点）
- 添加两条：
  - `gh.<你的域>` → 反代 github.com
  - `ghapi.<你的域>` → 反代 api.github.com

绑成功的标志（两处都要满足）：

- Domains & Routes 列表中 Type 显示 **Custom Domain**（不是 Route）
- 域名的 **DNS → Records** 页自动出现 `gh` / `ghapi` 两条 A/AAAA 记录

## 5. 验证反代通不通

服务器上执行：

```bash
curl -m 8 -sS -o /dev/null -w '%{http_code}\n' \
  https://gh.<你的域>/login/oauth/access_token -d 'client_id=test'
```

**返回 404 = 通了。** 不要怀疑：GitHub 对不存在的 client_id 就是返回 404，
直连官方端点（能连的网络）做同样请求也是 404——两边一致说明反代忠实转发。

> 对照实验记录：`real: 404` vs `proxy: 404`，行为完全一致。

❌ 超时/000 → DNS 没生效或绑成了 Route
❌ `workers.dev` 原始域名测试不通属正常（国内被墙），只看自定义域

## 6. 应用侧切换（本项目）

本项目已把 GitHub 的 token/user 端点参数化（提交 `a913851`）。

服务器 `.env`（docker-compose.yml 同目录）加两行：

```bash
GITHUB_TOKEN_URL=https://gh.recordlife.top/login/oauth/access_token
GITHUB_USER_URL=https://ghapi.recordlife.top/user
```

相关文件：

| 文件                                                                                   | 作用                                                    |
| -------------------------------------------------------------------------------------- | ------------------------------------------------------- |
| `apps/server/src/main/java/com/record/common/config/AppProperties.java`                | `Github` 配置类 `tokenUrl`/`userUrl` 字段（默认官方）   |
| `apps/server/src/main/java/com/record/integration/oauth/impl/GithubOAuthProvider.java` | 改读配置而非硬编码常量                                  |
| `apps/server/src/main/resources/application.yaml`                                      | `app.oauth.github.token-url` / `user-url`（env 可覆盖） |
| `docker-compose.yml`                                                                   | `GITHUB_TOKEN_URL` / `GITHUB_USER_URL` 透传             |
| `.env.example`                                                                         | 两行注释模板                                            |

**注意**：改的是 Java 代码 → 必须 `docker compose build server && docker compose up -d server`；
只改 `.env` 才可以只 `up -d`（`restart` 永远不重读 `.env`）。

## 7. 端到端验证

登录页 → GitHub 登录 → 授权 → 回跳成功。

排查清单（按链路顺序）：

| 症状                             | 检查                                                                                      |
| -------------------------------- | ----------------------------------------------------------------------------------------- |
| `redirect_uri is not associated` | GitHub App 后台 Redirect URIs 与应用发起的不一致（GitHub App 是前缀匹配）                 |
| 回调落 localhost                 | 服务器 `.env` 缺 `GITHUB_REDIRECT_URI`，或改了没 `up -d`；`printenv` 验证                 |
| 授权页能开但回调后超时           | token 交换走服务器直连 → 本教程场景                                                       |
| 登录成功但前端跳 localhost       | `.env` 缺 `OAUTH_FRONTEND_CALLBACK_URL`                                                   |
| 端到端不通时看日志               | `docker compose logs server --tail 100 \| grep -i github`（代码有 `[GitHub OAuth]` 前缀） |

## 8. 回滚

- `.env` 删掉 `GITHUB_TOKEN_URL` / `GITHUB_USER_URL` 两行 → 自动回官方直连（代码默认值），无需改代码
- 彻底不用：CF 删 Worker；NS 在注册商处改回原 DNS 服务商（改回前确认原记录还在）

## 9. 附：GitHub OAuth 配置备忘

- 应用类型看 client_id 前缀：`Ov23li` = GitHub App（前缀匹配回调），`Iv1` = OAuth App（全等匹配）
- GitHub App 最多 10 条 Redirect URI → 本地 `http://localhost:18080/api/auth/github/callback` 与
  生产 `https://<域>/api/auth/github/callback` 可以共存，不必来回改
- 本地开发建议 `.env` 不配 `GITHUB_TOKEN_URL/USER_URL`（走官方直连，本地网络通）
