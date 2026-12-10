<script setup lang="ts">
import { computed, ref, watch } from "vue";
import draggable from "vuedraggable";
import { Close, Plus, Rank, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import {
  getMenuList,
  getRoleMenuIds,
  assignRoleMenus,
  type MenuVO,
  type RoleVO
} from "@/api/system";

defineOptions({ name: "MenuAssignDialog" });

const props = defineProps<{
  modelValue: boolean;
  role: RoleVO | null;
}>();
const emit = defineEmits<{
  (e: "update:modelValue", value: boolean): void;
  (e: "saved"): void;
}>();

type MenuRow = MenuVO & {
  depth: number;
  parentName?: string;
};

const visible = computed({
  get: () => props.modelValue,
  set: value => emit("update:modelValue", value)
});

/** 系统管理接口仅 admin 角色可访问，非 admin 角色不允许分配系统菜单。 */
const canAssignSystem = computed(() => props.role?.name === "admin");

const TYPE_LABELS: Record<number, string> = {
  1: "目录",
  2: "页面",
  3: "按钮"
};

const loading = ref(false);
const saving = ref(false);
const menuRows = ref<MenuRow[]>([]);
const assignedIds = ref<Set<string>>(new Set());
const assigned = ref<MenuRow[]>([]);
const available = ref<MenuRow[]>([]);
const search = ref("");
/** 拖拽中：给两栏加落点高亮，松手后还原 */
const dragging = ref(false);

const menuById = computed(() => {
  const map = new Map<string, MenuRow>();
  menuRows.value.forEach(row => map.set(String(row.id), row));
  return map;
});

function buildRows(menus: MenuVO[]): MenuRow[] {
  const byId = new Map<string, MenuVO>();
  menus.forEach(item => byId.set(String(item.id), item));
  const children = new Map<string, MenuVO[]>();
  const roots: MenuVO[] = [];
  menus.forEach(item => {
    const parentKey = item.parentId == null ? "" : String(item.parentId);
    if (!parentKey || !byId.has(parentKey)) {
      roots.push(item);
    } else {
      const list = children.get(parentKey) ?? [];
      list.push(item);
      children.set(parentKey, list);
    }
  });
  const rankOf = (item: MenuVO) => Number(item.meta?.rank ?? 0);
  const sortList = (list: MenuVO[]) =>
    list.sort(
      (a, b) =>
        rankOf(a) - rankOf(b) || String(a.id).localeCompare(String(b.id))
    );

  const result: MenuRow[] = [];
  const walk = (item: MenuVO, depth: number, parent?: MenuVO) => {
    result.push({
      ...item,
      depth,
      parentName: parent?.name
    });
    const kids = children.get(String(item.id));
    if (kids?.length) {
      sortList(kids).forEach(child => walk(child, depth + 1, item));
    }
  };
  sortList(roots).forEach(root => walk(root, 0));
  return result;
}

function match(row: MenuRow, keyword: string) {
  if (!canAssignSystem.value && (row.path || "").startsWith("/system")) {
    return false;
  }
  if (!keyword.trim()) return true;
  const kw = keyword.trim().toLowerCase();
  return (
    (row.name || "").toLowerCase().includes(kw) ||
    String(row.meta?.title ?? "")
      .toLowerCase()
      .includes(kw) ||
    (row.path || "").toLowerCase().includes(kw)
  );
}

function syncLists() {
  const sorted = menuRows.value;
  assigned.value = sorted.filter(row => assignedIds.value.has(String(row.id)));
  available.value = sorted.filter(
    row => !assignedIds.value.has(String(row.id)) && match(row, search.value)
  );
}

function ancestorsOf(row: MenuRow): string[] {
  const ids: string[] = [];
  let current: MenuRow | undefined = row;
  let guard = 0;
  while (current?.parentId != null && guard++ < 16) {
    const parent = menuById.value.get(String(current.parentId));
    if (!parent) break;
    ids.push(String(parent.id));
    current = parent;
  }
  return ids;
}

function descendantsOf(id: string): string[] {
  const ids: string[] = [];
  let frontier = [id];
  let guard = 0;
  while (frontier.length && guard++ < 32) {
    const next: string[] = [];
    menuRows.value.forEach(row => {
      if (row.parentId != null && frontier.includes(String(row.parentId))) {
        next.push(String(row.id));
      }
    });
    ids.push(...next);
    frontier = next;
  }
  return ids;
}

function addMenu(row: MenuRow) {
  if (!canAssignSystem.value && (row.path || "").startsWith("/system")) {
    message("系统管理菜单仅管理员角色可分配", { type: "warning" });
    return;
  }
  const set = new Set(assignedIds.value);
  set.add(String(row.id));
  ancestorsOf(row).forEach(id => set.add(id));
  assignedIds.value = set;
  syncLists();
}

function removeMenu(row: MenuRow) {
  const set = new Set(assignedIds.value);
  set.delete(String(row.id));
  descendantsOf(String(row.id)).forEach(id => set.delete(id));
  assignedIds.value = set;
  syncLists();
}

function onAssignedChange(event: any) {
  const added: MenuRow | undefined = event?.added?.element;
  if (added) {
    addMenu(added);
    return;
  }
  // 已在「已分配」内部拖动排序：保留新顺序，不要按树序重建，否则排序会立刻被弹回
  if (event?.moved) return;
  syncLists();
}

/** 从右栏拖回左栏 = 移除：左栏是派生列表，按 assignedIds 重算一遍即可 */
function onAvailableChange(event: any) {
  const added: MenuRow | undefined = event?.added?.element;
  if (added) {
    removeMenu(added);
    return;
  }
  if (event?.moved) return;
  syncLists();
}

async function load() {
  if (!props.role) return;
  loading.value = true;
  try {
    const [menuRes, idRes] = await Promise.all([
      getMenuList(),
      getRoleMenuIds(props.role.id)
    ]);
    if (menuRes.code === 0) {
      menuRows.value = buildRows(menuRes.data ?? []);
    }
    if (idRes.code === 0) {
      assignedIds.value = new Set((idRes.data ?? []).map(String));
    }
    syncLists();
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!props.role) return;
  saving.value = true;
  try {
    const { code, message: msg } = await assignRoleMenus(
      props.role.id,
      Array.from(assignedIds.value)
    );
    if (code === 0) {
      message("权限已保存", { type: "success" });
      visible.value = false;
      emit("saved");
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

watch(
  () => props.modelValue,
  value => {
    if (value) {
      search.value = "";
      load();
    }
  }
);

watch(search, syncLists);
</script>

<template>
  <el-dialog
    v-model="visible"
    title="分配菜单与按钮权限"
    width="920px"
    top="6vh"
    destroy-on-close
  >
    <p
      class="lr-muted"
      style="margin: 0 0 14px; font-size: 12.5px; line-height: 1.7"
    >
      左侧拖到右侧即可分配；拖回左侧或点「×」移除。父级会随子项自动带出/移除。
    </p>

    <div v-loading="loading" class="assign-grid">
      <section class="assign-pane" :class="{ 'is-drop-target': dragging }">
        <header class="assign-head">
          <span class="lr-strong">可分配</span>
          <span class="lr-muted" style="font-size: 11.5px">
            {{ available.length }} 项
          </span>
        </header>
        <div class="assign-search">
          <el-input
            v-model="search"
            placeholder="搜索名称或路径"
            clearable
            :prefix-icon="Search"
          />
        </div>
        <draggable
          v-model="available"
          class="assign-list"
          :group="{ name: 'menus', pull: 'clone', put: true }"
          :clone="item => item"
          :sort="false"
          item-key="id"
          :animation="160"
          :force-fallback="true"
          fallback-class="assign-ghost"
          ghost-class="assign-card-ghost"
          chosen-class="assign-card-chosen"
          @change="onAvailableChange"
          @start="dragging = true"
          @end="dragging = false"
        >
          <template #item="{ element }">
            <div class="assign-card">
              <span class="assign-drag" aria-hidden="true">
                <el-icon :size="13"><Rank /></el-icon>
              </span>
              <div class="assign-main">
                <span
                  class="lr-chip assign-badge"
                  :class="`is-type-${element.menuType}`"
                >
                  {{ TYPE_LABELS[element.menuType] || element.menuType }}
                </span>
                <span
                  class="assign-name"
                  :title="element.meta?.title || element.name"
                >
                  {{ element.meta?.title || element.name }}
                </span>
              </div>
              <button
                class="assign-action"
                type="button"
                title="添加"
                @click="addMenu(element)"
              >
                <el-icon :size="13"><Plus /></el-icon>
              </button>
            </div>
          </template>
        </draggable>
        <LrEmpty
          v-if="!loading && available.length === 0"
          title="没有可分配的菜单"
          description="换一个关键词，或全部菜单都已分配。"
        />
      </section>

      <section
        class="assign-pane assign-pane-target"
        :class="{ 'is-drop-target': dragging }"
      >
        <header class="assign-head">
          <span class="lr-strong">已分配</span>
          <span class="lr-muted" style="font-size: 11.5px">
            {{ assigned.length }} 项
          </span>
        </header>
        <div class="assign-search">
          <span class="lr-muted" style="font-size: 11.5px">
            父级会随子项自动带出
          </span>
        </div>
        <draggable
          v-model="assigned"
          class="assign-list"
          :group="{ name: 'menus', pull: true, put: true }"
          item-key="id"
          :animation="160"
          :force-fallback="true"
          fallback-class="assign-ghost"
          ghost-class="assign-card-ghost"
          chosen-class="assign-card-chosen"
          @change="onAssignedChange"
          @start="dragging = true"
          @end="dragging = false"
        >
          <template #item="{ element }">
            <div class="assign-card is-assigned">
              <span class="assign-drag" aria-hidden="true">
                <el-icon :size="13"><Rank /></el-icon>
              </span>
              <div class="assign-main">
                <span
                  class="lr-chip assign-badge"
                  :class="`is-type-${element.menuType}`"
                >
                  {{ TYPE_LABELS[element.menuType] || element.menuType }}
                </span>
                <span
                  class="assign-name"
                  :title="element.meta?.title || element.name"
                >
                  {{ element.meta?.title || element.name }}
                </span>
              </div>
              <button
                class="assign-action is-remove"
                type="button"
                title="移除"
                @click="removeMenu(element)"
              >
                <el-icon :size="13"><Close /></el-icon>
              </button>
            </div>
          </template>
        </draggable>
        <LrEmpty
          v-if="!loading && assigned.length === 0"
          title="还没有分配任何菜单"
          description="从左侧拖入，或点某一项右侧的「+」。"
        />
      </section>
    </div>

    <template #footer>
      <div class="assign-foot">
        <span class="lr-muted" style="font-size: 12px">
          已选 {{ assignedIds.size }} 项（含自动补齐的父级）
        </span>
        <span style="flex: 1" />
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          保存权限
        </el-button>
      </div>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.assign-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  min-height: 420px;
}

.assign-pane {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 12px;
  transition:
    border-color 140ms ease,
    box-shadow 140ms ease;
}

.assign-pane-target {
  background: var(--lr-surface);
}

/* 拖拽中：两栏都描边提示可落点 */
.assign-pane.is-drop-target {
  border-color: var(--lr-primary);
  box-shadow: 0 0 0 3px var(--lr-primary-soft);
}

.assign-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 12px 14px 8px;
}

.assign-search {
  padding: 0 12px 8px;
}

.assign-list {
  flex: 1;
  padding: 0 8px 10px;
  overflow: auto;
}

.assign-card {
  display: flex;
  gap: 8px;
  align-items: center;
  min-height: 40px;
  padding: 6px 8px 6px 6px;
  margin-bottom: 6px;
  font-size: 12.5px;
  color: var(--lr-ink);
  cursor: grab;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: 10px;
  box-shadow: 0 1px 2px rgb(20 23 42 / 4%);
  transition:
    border-color 120ms ease,
    box-shadow 120ms ease,
    transform 120ms ease;
}

.assign-card:hover {
  border-color: var(--lr-line-strong);
  box-shadow: var(--lr-shadow);
}

.assign-card:active {
  cursor: grabbing;
}

.assign-card.is-assigned {
  background: var(--lr-surface-2);
}

/* 拖拽手柄：只是视觉提示，实际整卡可拖 */
.assign-drag {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 18px;
  height: 22px;
  color: var(--lr-ink-4);
}

.assign-main {
  display: flex;
  flex: 1;
  gap: 7px;
  align-items: center;
  min-width: 0;
}

.assign-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

/* 类型徽标：目录灰 / 页面靛 / 按钮紫，和树形语义保持一致 */
.assign-badge.is-type-1 {
  --chip-color: #64748b;
  --chip-bg: rgb(100 116 139 / 10%);
}

.assign-badge.is-type-2 {
  --chip-color: var(--lr-primary);
  --chip-bg: var(--lr-primary-soft);
}

.assign-badge.is-type-3 {
  --chip-color: #8b5cf6;
  --chip-bg: rgb(139 92 246 / 10%);
}

.assign-action {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 24px;
  height: 24px;
  color: var(--lr-primary);
  cursor: pointer;
  background: var(--lr-primary-soft);
  border: 0;
  border-radius: 7px;
  opacity: 0;
  transition: opacity 120ms ease;
}

.assign-card:hover .assign-action,
.assign-card:focus-within .assign-action {
  opacity: 1;
}

.assign-action.is-remove {
  color: var(--lr-danger);
  background: rgb(229 72 77 / 10%);
}

/* 跟随鼠标的克隆体 */
:global(.assign-ghost) {
  padding: 8px 12px;
  font-size: 12.5px;
  color: var(--lr-primary);
  background: var(--lr-surface);
  border: 1px solid rgb(79 70 229 / 35%);
  border-radius: 10px;
  box-shadow: 0 18px 34px -20px rgb(20 23 42 / 45%);
  opacity: 0.95 !important;
}

/* 拖动时原位置留下的占位 */
.assign-card-ghost {
  background: var(--lr-primary-soft);
  border: 1px dashed var(--lr-primary);
  box-shadow: none;
  opacity: 0.5;
}

.assign-card-chosen {
  box-shadow: 0 12px 26px -16px rgb(20 23 42 / 40%);
}

.assign-foot {
  display: flex;
  align-items: center;
  width: 100%;
}
</style>
