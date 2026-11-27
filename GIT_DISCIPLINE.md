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
- 文档中不写具体日期/时间戳/一次性事件记录,保持通用模板风格,可复用为 skill。
