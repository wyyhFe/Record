# PC 页面：手写 App* 控件 → Element Plus el-* 替换规范（v1）

目标：把 `lifeRecord-desktop/src/views/**` 中引用已删除的手写控件（AppButton/AppInput/AppTextarea/AppSelect/AppBadge/AppSegTabs/AppModal/AppTable/AppChip/AppSwitch）的模板，逐一替换为 Element Plus `el-*` 全局组件。
已删除的 .vue 文件：src/components/ui/{AppButton,AppInput,AppTextarea,AppSelect,AppBadge,AppSegTabs,AppModal,AppTable,AppChip,AppSwitch}.vue
Element Plus 2.14.8 已安装；main.ts 已 `app.use(ElementPlus)` + 引入 CSS；src/components.d.ts 已声明全局组件（El*）；src/styles/app.css 已加 el-* 主题对齐 + `.field .el-input__wrapper` 等微调。
**保留不改**：src/components/ui/{AppCard,AppEmpty,AppGroupRow,AppPageHead,AppSectionRow,AppStatCard,AppTintBox,AppAvatar,EmojiPickerPopup,GlobalLoadingBar,LineIcon,MediaPicker,TagChip}.vue

## 通用规则
1. 每个文件：`<script setup>` 里**删除**对已删组件的 `import ... from '@/components/ui/AppXxx.vue'`。保留对保留组件的 import。
2. 模板里把 `<AppXxx ...>...</AppXxx>` 换成对应 `el-*`，prop 按下表翻译。**保留页面自身的 scoped 样式类**（.field/.picker-row/.icon-cell/.mnav/.card-link/.auth-*/.quick-row 等原样保留），只替换组件标签，不删样式。
3. **EIO 教训**：不要 write 覆盖已存在文件（ReplaceFileW EIO）。改写后写入 `<file>.new`，然后 `Move-Item -Force <file>.new <file>`。
4. 不引入多余 wrapper：能用原样 `.field` 结构就保留（el-input 用 placeholder + 上方 label 由页面的 .field label 承担）。但**AppInput 自带 label 渲染**——页面里 `<AppInput label="X" .../>` 时，把 label 提到 `.field` 结构：`<div class="field"><label>X</label><el-input .../></div>`（若外层已有 .field 则只塞 el-input）。
5. 每改完一组文件跑 `npx vue-tsc --noEmit`（工作目录 lifeRecord-desktop），必须 0 错再收。

## 组件翻译表

### AppButton → el-button
- variant: `primary`→`type="primary"`（默认即可，或 type="primary"）；`ghost`→`plain`（可加 class，去掉默认蓝）；`soft`→`class="is-soft"`；`danger`→`type="danger"`（原 .btn-danger 是浅底红字 → 用 `class="is-danger-soft"` 更贴近）；`link`→`link`（`type="primary" link`）。
- size: `sm`→`size="small"`；`md`→默认（`size="default"` 或不传）；`lg`→`size="large"`。
- `block`→`class="is-block"`（app.css 已定义 .el-button.is-block 全宽）。
- `disabled`/`loading`→同名 el-button prop。
- 默认插槽→el-button 文本；icon 用 el-icon 包裹或保留 LineIcon 在 slot 内。
- 文本类小按钮（mini-ghost/auth-link/section-link/card-link/mnav/mnav-btn/picker-row/quick-row/freq-chip/icon-cell/addbook）**不是 AppButton**，保持原生 button 不动。
- `text-danger` 样式类：在 el-button 上加 `class="text-danger"`（若 .btn-danger 语义）。

### AppInput → el-input（包 .field 结构时）
- `<AppInput v-model="x" label="L" placeholder="P" ... />` → `<div class="field"><label>L</label><el-input v-model="x" placeholder="P" .../></div>`；若页面已有 `.field` 包裹则只放 `<el-input>`。
- type="password"→`type="password"`（el-input 有 show-password 可选，保留原语义用 type="password"）。maxlength→`maxlength`（数字）。`@keyup.enter`→`@keyup.enter`。`autocomplete`→`autocomplete`。`readonly`→`readonly`。`disabled`→`disabled`。
- **不要用 el-form-item**（会加多余布局）；label 用 `.field > label` 原生。
- 大金额输入 `.amount-input`（ledger/edit）保持原生 input，**不替换**。

### AppTextarea → el-input type="textarea"
- `<AppTextarea v-model label rows maxlength />` → `<el-input type="textarea" v-model="x" :rows="N" :maxlength="M" placeholder ... />`。外层 .field label 同上。showCount→`show-word-limit`。

### AppSelect → el-select + el-option
- `<AppSelect v-model options=[{label,value,disabled}] placeholder />` → `<el-select v-model="x" placeholder="P"><el-option v-for="o in options" :key="o.value" :label="o.label" :value="o.value" :disabled="o.disabled"/></el-select>`。外层 .field label 同上。

### AppBadge → el-tag
- `<AppBadge variant=indigo|green|amber|rose|gray text>` → `<el-tag size="small" :type="...">text</el-tag>`；type 映射 indigo→`primary`、green→`success`、amber→`warning`、rose→`danger`、gray→`info`。带 `dot` 时用 el-badge is-dot 或简化 el-tag。**页面用 `--primary`/`--green`/`--amber`/`--rose` 类 + 文本的场景可保留原生 span**（badge-* 类还在 app.css）。仅当确实用了 AppBadge 组件才替换。

### AppSegTabs → el-segmented
- `<AppSegTabs v-model="x" :items="[{label,value}]" />` → `<el-segmented v-model="x" :options="items.map(i=>({label:i.label,value:i.value}))" />`。若 items 是 readonly，用 computed 转普通数组。`@change="onChange"`→`@change`。size block→加 class="w-full"。
- v-model 值为 number 时 el-segmented 的 value 需为 number（原 items.value 是 number）；el-segmented 用 label 作为显示 key，value 作为值——**注意 el-segmented 的 options 用 label 匹配，v-model 需与 option.value 类型一致**。

### AppModal → el-dialog
- `<AppModal :show="s" title @update:show="...">body<template #footer>...</template></AppModal>` → `<el-dialog :model-value="s" :title="title" @update:model-value="...">body<template #footer>...</template></el-dialog>`。width 传 `:width="W"`（number/string）。closeOnMask→`:close-on-click-modal`。原 modal-mask/modal-card scoped 样式删除。

### AppTable → el-table + el-table-column
- columns 定义（title/key/width/align/badge/badgeVariant/slot/formatter）→ 模板里逐个 `<el-table-column prop label width align>`；`#cell-{key}` 作用域插槽→`<el-table-column ...><template #default="{row}">...</template></el-table-column>`。
- `<AppTable :columns="cols" :data="rows" rowKey="id" emptyText @row-click>` → `<el-table :data="rows" row-key="id" @row-click="...">`. 空态：el-table 默认无数据占位，可保留 `<el-empty>` 或 el-table empty slot。
- badge 列：`<el-tag :type="...">{{row.badge}}</el-tag>`。
- 保留表格内 `.table` 语义：el-table 自带，删掉页面里 .table th/td 相关样式可留（不冲突）。

### AppChip → el-tag
- `<AppChip variant=primary|soft|outline|disabled text closable @close>` → `<el-tag :type="..." :closable="closable" @close>`. primary→type=primary（实底会太重，用 effect="light" + type=primary）；soft→effect="light" type=primary；outline→effect="plain"；disabled→effect="plain" disabled。圆角：加 class="rounded-full"。

### AppSwitch → el-switch
- `<AppSwitch v-model label desc disabled>` → 保持行结构：`.group-row` 内 `<el-switch v-model="x" :disabled/>` + 左侧 label/desc 文本。原 AppSwitch 是整行（label+desc+switch），页面模板已包行结构则只放 el-switch。静态开关（setting 页 :model-value）→ `<el-switch :model-value="true" disabled/>` 或 active 态。

## 已知页面清单（37 个，全部要改）
auth/login, auth/register, auth/forgot, auth/callback, auth/reset-password,
home/index, diary/index, diary/edit/index, diary/detail/index,
ledger/index, ledger/edit/index, ledger/books/index, ledger/monthly/index,
checkin/index, checkin/edit/index, checkin/history/index, checkin/medals/index,
memorial/index, memorial/edit/index, memory/index,
discover/index, discover/user-profile/index,
profile/index, profile/edit/index, profile/reminder/index, profile/recycle/index, profile/tags/index, profile/card/index,
account/security/index, account/identities/index, account/devices/index,
notifications/index, setting/index,
ai/index, ai/bill-analysis/index,
not-found.vue, wip.vue

## 验证
- `npx vue-tsc --noEmit`（workdir=lifeRecord-desktop）0 错。
- `npm run build` 通过。
- 浏览器冒烟（playwright http://127.0.0.1:5174）：/login、/（注入 token）、/setting 渲染，0 console error。
