<script setup lang="ts">
import { computed, nextTick, ref, watch } from "vue";
import { useRouter } from "vue-router";
import { match } from "pinyin-pro";
import { useEventListener } from "@vueuse/core";
import { Search } from "@element-plus/icons-vue";
import { usePermissionStoreHook } from "@/store/modules/permission";
import LrIcon from "@/components/lr/LrIcon.vue";

defineOptions({ name: "MenuSearch" });

const props = withDefaults(
  defineProps<{
    /** 管理台只搜管理台菜单，C 端只搜自己的记录页 */
    mode?: "admin" | "user";
    triggerClass?: string;
    /** 传了文字就渲染成左侧栏的「图标 + 文字」快捷项 */
    label?: string;
  }>(),
  { mode: "admin", triggerClass: "lr-icon-btn" }
);

const router = useRouter();
const permissionStore = usePermissionStoreHook();

const HISTORY_KEY = "lr-menu-search-history";
const HISTORY_LIMIT = 6;

/** C 端已并入快捷操作/占位跳转的旧菜单，不再出现在搜索结果里 */
const USER_HIDDEN_PATHS = new Set(["/me/notifications", "/me/profile"]);

type Entry = { path: string; title: string; icon?: string };

const visible = ref(false);
const keyword = ref("");
const activeIndex = ref(0);
const inputRef = ref<HTMLInputElement>();
const history = ref<Entry[]>(readHistory());

function readHistory(): Entry[] {
  try {
    const raw = localStorage.getItem(HISTORY_KEY);
    const list = raw ? JSON.parse(raw) : [];
    return Array.isArray(list) ? list.slice(0, HISTORY_LIMIT) : [];
  } catch {
    return [];
  }
}

function writeHistory(list: Entry[]) {
  try {
    localStorage.setItem(HISTORY_KEY, JSON.stringify(list));
  } catch {
    // 隐私模式下写不进去不影响本次搜索
  }
}

/** 把菜单树拍平成可跳转的叶子列表 */
const flatMenus = computed<Entry[]>(() => {
  const out: Entry[] = [];
  const walk = (nodes: any[], inheritedIcon?: string) => {
    nodes.forEach(node => {
      if (!node || node.meta?.showLink === false) return;
      if (props.mode === "user" && USER_HIDDEN_PATHS.has(node.path)) return;
      const layout = node.meta?.layout;
      if (props.mode === "user" ? layout !== "user" : layout === "user") return;
      const icon = node.meta?.icon ?? inheritedIcon;
      if (Array.isArray(node.children) && node.children.length) {
        walk(node.children, icon);
        return;
      }
      if (!node.path) return;
      out.push({
        path: node.path,
        title: node.meta?.title ?? node.name ?? node.path,
        icon
      });
    });
  };
  walk(permissionStore.wholeMenus ?? []);
  return out;
});

function hit(entry: Entry, kw: string): boolean {
  const title = entry.title.toLowerCase();
  if (title.includes(kw)) return true;
  // 关键词是 ASCII 时再按拼音模糊匹配

  if (!/^[\x00-\x7f]+$/.test(kw)) return false;
  return Boolean(match(title, kw));
}

const results = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  if (!kw) return [];
  return flatMenus.value.filter(entry => hit(entry, kw)).slice(0, 20);
});

const list = computed(() =>
  keyword.value.trim() ? results.value : history.value
);

watch(list, () => {
  activeIndex.value = 0;
});

function open() {
  visible.value = true;
  keyword.value = "";
  activeIndex.value = 0;
}

function move(step: number) {
  if (!visible.value || list.value.length === 0) return;
  activeIndex.value =
    (activeIndex.value + step + list.value.length) % list.value.length;
}

function remember(entry: Entry) {
  const next = [
    entry,
    ...history.value.filter(item => item.path !== entry.path)
  ];
  history.value = next.slice(0, HISTORY_LIMIT);
  writeHistory(history.value);
}

function select(entry?: Entry) {
  const target = entry ?? list.value[activeIndex.value];
  if (!target) return;
  remember(target);
  visible.value = false;
  if (router.currentRoute.value.path !== target.path) {
    router.push(target.path);
  }
}

function onEnter() {
  select();
}

function focusInput() {
  nextTick(() => inputRef.value?.focus());
}

// 全局快捷键：Ctrl/⌘ + K 呼出；Esc 关闭。
// 用捕获阶段监听，避免弹窗聚焦陷阱把按键吞掉。
useEventListener(
  document,
  "keydown",
  (event: KeyboardEvent) => {
    if ((event.ctrlKey || event.metaKey) && event.key.toLowerCase() === "k") {
      event.preventDefault();
      visible.value ? (visible.value = false) : open();
      return;
    }
    if (event.key === "Escape" && visible.value) {
      visible.value = false;
    }
  },
  { capture: true }
);
</script>

<template>
  <button
    :class="props.triggerClass"
    type="button"
    aria-label="搜索菜单"
    :aria-expanded="visible"
    title="搜索菜单（Ctrl K）"
    @click="open"
  >
    <template v-if="props.label">
      <span class="uc-rail-icon">
        <el-icon :size="18"><Search /></el-icon>
      </span>
      <span class="uc-rail-label">{{ props.label }}</span>
    </template>
    <el-icon v-else :size="17"><Search /></el-icon>
  </button>

  <el-dialog
    v-model="visible"
    append-to-body
    align-center
    width="560px"
    :show-close="false"
    class="menu-search-dialog"
    @opened="focusInput"
  >
    <div class="ms-head">
      <el-icon :size="16" class="ms-head-icon"><Search /></el-icon>
      <input
        ref="inputRef"
        v-model="keyword"
        class="ms-input"
        placeholder="搜索菜单，支持拼音"
        @keydown.down.prevent="move(1)"
        @keydown.up.prevent="move(-1)"
        @keydown.enter.prevent="onEnter"
      />
      <kbd class="ms-kbd">ESC</kbd>
    </div>

    <div class="ms-list">
      <button
        v-for="(entry, index) in list"
        :key="entry.path"
        type="button"
        class="ms-item"
        :class="{ 'is-active': index === activeIndex }"
        @mouseenter="activeIndex = index"
        @click="select(entry)"
      >
        <span class="ms-item-icon">
          <LrIcon :name="entry.icon" :size="16" />
        </span>
        <span class="ms-title">{{ entry.title }}</span>
        <span v-if="!keyword.trim()" class="ms-tag">最近</span>
      </button>

      <div v-if="list.length === 0" class="ms-empty">
        {{ keyword.trim() ? "没有匹配的菜单" : "输入关键词开始搜索" }}
      </div>
    </div>

    <div class="ms-foot">
      <span>↑↓ 选择</span>
      <span>Enter 打开</span>
      <span>Ctrl K 呼出</span>
    </div>
  </el-dialog>
</template>

<style scoped lang="scss">
.ms-head {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 0 4px 12px;
  border-bottom: 1px solid var(--lr-line);
}

.ms-head-icon {
  color: var(--lr-ink-3);
}

.ms-input {
  flex: 1;
  min-width: 0;
  height: 34px;
  font-size: 15px;
  color: var(--lr-ink);
  background: transparent;
  border: 0;
  outline: none;
}

.ms-input::placeholder {
  color: var(--lr-ink-4);
}

.ms-kbd {
  padding: 2px 6px;
  font-family: inherit;
  font-size: 10px;
  color: var(--lr-ink-4);
  background: var(--lr-surface-soft);
  border-radius: 5px;
}

.ms-list {
  max-height: 360px;
  padding: 8px 0;
  overflow-y: auto;
}

.ms-item {
  display: flex;
  gap: 10px;
  align-items: center;
  width: 100%;
  padding: 9px 10px;
  font-size: 13px;
  color: var(--lr-ink-2);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 9px;
}

.ms-item.is-active {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
}

.ms-item-icon {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  background: var(--lr-surface-soft);
  border-radius: 7px;
}

.ms-item.is-active .ms-item-icon {
  background: transparent;
}

.ms-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ms-tag {
  font-size: 10.5px;
  color: var(--lr-ink-4);
}

.ms-empty {
  padding: 28px 12px;
  font-size: 12.5px;
  color: var(--lr-ink-4);
  text-align: center;
}

.ms-foot {
  display: flex;
  gap: 16px;
  justify-content: center;
  padding-top: 10px;
  font-size: 11px;
  color: var(--lr-ink-4);
  border-top: 1px solid var(--lr-line);
}
</style>
