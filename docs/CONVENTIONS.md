# Git 分支与提交纪律

> 本文档由用户要求记录,防止 AI 助手遗忘。**每次开始修代码前先读一遍。**

## 铁律

### 1. 禁止直接在 main 上修复/开发

- **任何**代码修改(修复 bug、新功能、重构)必须在 fix/ 或 feat/ 分支上进行。
- main 上只允许两件事:合并 fix/feat 分支、release bot 的自动 changelog 提交。

### 2. 标准修复流程

```bash
# ① 从 main 最新点切出修复分支
git checkout main && git pull --ff-only
git checkout -b fix/<批次主题>       # 一个验证批次一个分支

# ② 在分支上修复: 所有修改攒齐、确认改完后再一次性 commit(gitmoji 前缀,commitlint 强制)
git add <files>
git commit -m ':bug: fix(scope): 修复描述'

# ③ 推分支 → 【等用户在服务器验证】 → 合并 → 推 main
git push -u origin fix/<批次主题>
# ⚠️ 分支推上去后【不要立即合 main】!
# 用户会先在服务器上切到该分支拉代码验证,验证通过明确说"合到 main"后才执行:
git checkout main
git merge --ff-only fix/<批次主题>   # 必须干净快进;若分叉先 git pull --rebase origin main
git push origin main
```

### 2.1 分支验证制（重要）

- **推 fix 分支 ≠ 可以合 main**。分支推送后，等用户在服务器 `git checkout fix/<主题> && git pull` 验证。
- 用户验证通过并明确指示（如"合到 main"）后才合并推送 main。
- **分支按验证批次建,不按主题建**:一轮修改统一做完、统一提交到**同一个分支**,推上去让用户验证一次;不要每改一个小点就开一个新 fix 分支(分支爆炸)。
- **一个批次一个提交**:同一批次的所有修改**攒齐、确认改完后再一次性 commit**,不要每改一处就提交一次。同一问题被拆成多个提交时,推送前先 squash 合并成一个。
- 注意：release bot 只监听 main，推 fix 分支不会触发发版，所以验证期间无副作用。
- 多个待验证分支并存时，各自独立验证、依次合并。

### 3. fix 分支处理约定

- **默认保留**:修复合入 main 后,fix 分支**不删除**(本地和远端都保留),用户会指定保留哪些。
- 临时中间分支(如 cleanup/_、实验分支)可删,但 fix/_ 一律保留。

### 4. release bot(自动发版)

- `.github/workflows/release.yml` 配置为 **push main 即自动发版**(semantic-release + gitmoji)。
- gitmoji → 版本号:`:boom:` major / `:sparkles:` minor / `:bug:` patch,其余 gitmoji 不发版。
- 推 main 后 bot 会自动:加一个 `docs(changelog): vX.Y.Z` 提交 → 打 tag → 建 GitHub Release。
- **后果**:force push / 重写历史会再次触发发版,清理历史时要有预期。
- 若某天想停止自动发版:删掉 release.yml 中 `push: branches: [main]` 两行,保留 `workflow_dispatch`。

### 5. 历史清理与危险操作

- 历史重写必须:①先跟用户确认范围 ②`--force-with-lease` ③预期 bot 会再发版。
- **严禁**:DROP 生产库、对远端 main 直接做未确认的 force push。

### 6. 其他约定

- 本地 skip-worktree 标记的文件(登录预填等本地私有配置)永不提交。
- 敏感信息(密码/API Key)不得入库;bootstrap-admin 等一律走 env。
- 提交信息格式:`<gitmoji> <type>(<scope>): 描述`,commitlint 会拦截无 gitmoji 的提交。
- 文档中不写具体日期/时间戳/一次性事件记录,保持通用模板风格,可复用为 skill（文档 front-matter 的 created/updated 元数据字段除外）。

## 文档写作纪律（借鉴 Magic-Resume/Magic-Resume docs 体系）

机器可读规则见 [`docs/_meta/rules.json`](./_meta/rules.json)（AI 生成新文档前先读它）。

### 模板先行

生成新文档**直接套用模板**，不要从零编结构：

| 类型 | 模板                                       | 用途                                                           |
| ---- | ------------------------------------------ | -------------------------------------------------------------- |
| spec | [`templates/spec.md`](./templates/spec.md) | 功能规划：需求/非目标/设计要点/验收标准/追溯                   |
| adr  | [`templates/adr.md`](./templates/adr.md)   | 架构决策记录：背景/决策/备选/影响（`adr/NNNN-kebab-title.md`） |
| todo | 各端 `todos/<端>/TODO.md`                  | 分端待办清单：勾选推进、完成归档；阶段说明可复用 tasks 模板    |

### Front-matter

每篇正式文档以 YAML front-matter 开头：`title / type / status / owner / created / updated / summary / scope / repos / related`（spec 另有 `batch` 对应 fix 分支）。

- `type`：`adr / spec / architecture / reference / review / guide / ops`；各端待办统一放 `todos/<端>/TODO.md`（不套 front-matter）
- `status` 生命周期：`Draft → Proposed → Accepted → Implemented/Living`，废弃走 `Superseded / Deprecated`（禁止跳状态，见 rules.json `transitions`）
- 被取代的文档移入 `docs/archive/` 并把 status 改为 `Superseded`

### 放置与命名

| 问题                         | 目录                                                  |
| ---------------------------- | ----------------------------------------------------- |
| 一个功能的需求/设计          | `specs/<feature-slug>/{spec,design}.md`               |
| 各端待办（未完成事项）       | 仓库根 `todos/<端>/TODO.md`（agent/server/web/admin） |
| 硬性的架构或技术决策         | `adr/`（`NNNN-kebab-title.md`）                       |
| 一次具体评审的结论快照       | `reviews/`                                            |
| 描述当前真实结构，随代码更新 | `architecture/`                                       |
| 照着做就能完成的操作         | `guide/`                                              |
| 线上排障与流程 runbook       | `ops/`                                                |

文件名一律英文 kebab-case，不在文件名里写版本、状态或中文。

### 权威归属

一个跨切面主题只保留一份权威文档；与外部系统的契约以后端/协议实际行为为准，本文档只写「如何消费」，不复制会漂移的正文（SSE 帧契约等先改 `todos/agent/agent-integration-plan.md` 再动代码）。

### 完成检查

- [ ] 文件放在正确目录（对照 rules.json `dir` 映射）
- [ ] front-matter 字段齐全、status 符合该 type 的合法值
- [ ] `docs/README.md` 索引已更新
- [ ] 旧路径引用已更新；被取代文档已移入 `archive/`
