<script setup lang="ts">
import { computed, ref, watch } from "vue";
import draggable from "vuedraggable";
import { Plus, Close, Search } from "@element-plus/icons-vue";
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
      左侧是没有分配的菜单与按钮，拖到右侧即可添加，也可以点「+」；添加子项会自动带上父级。
      右侧点「×」移除，移除父级会一并移除其下所有子项。
    </p>

    <div v-loading="loading" class="assign-grid">
      <section class="assign-pane">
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
          :group="{ name: 'menus', pull: 'clone', put: false }"
          :sort="false"
          :clone="item => item"
          item-key="id"
          :animation="140"
          :force-fallback="true"
          fallback-class="assign-ghost"
        >
          <template #item="{ element }">
            <div
              class="assign-item"
              :style="{ paddingLeft: `${10 + element.depth * 14}px` }"
            >
              <span class="assign-name">
                <span
                  class="lr-chip"
                  :style="{
                    '--chip-color':
                      element.menuType === 3
                        ? '#8b5cf6'
                        : element.menuType === 1
                          ? '#64748b'
                          : '#4f46e5',
                    '--chip-bg':
                      element.menuType === 3
                        ? 'rgb(139 92 246 / 10%)'
                        : element.menuType === 1
                          ? 'rgb(100 116 139 / 10%)'
                          : 'rgb(79 70 229 / 10%)'
                  }"
                >
                  {{ TYPE_LABELS[element.menuType] || element.menuType }}
                </span>
                {{ element.meta?.title || element.name }}
              </span>
              <button
                class="assign-add"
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

      <section class="assign-pane assign-pane-target">
        <header class="assign-head">
          <span class="lr-strong">已分配</span>
          <span class="lr-muted" style="font-size: 11.5px">
            {{ assigned.length }} 项
          </span>
        </header>
        <div class="assign-search">
          <span class="lr-muted" style="font-size: 11.5px">
            按树形顺序展示，父级会随子项自动添加
          </span>
        </div>
        <draggable
          v-model="assigned"
          class="assign-list"
          :group="{ name: 'menus', pull: true, put: true }"
          :sort="false"
          item-key="id"
          :animation="140"
          :force-fallback="true"
          fallback-class="assign-ghost"
          @change="onAssignedChange"
        >
          <template #item="{ element }">
            <div
              class="assign-item is-assigned"
              :style="{ paddingLeft: `${10 + element.depth * 14}px` }"
            >
              <span class="assign-name">
                <span class="assign-type">{{
                  TYPE_LABELS[element.menuType] || element.menuType
                }}</span>
                {{ element.meta?.title || element.name }}
              </span>
              <button
                class="assign-add is-remove"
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
  min-height: 380px;
}

.assign-pane {
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 12px;
}

.assign-pane-target {
  background: var(--lr-surface);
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

.assign-item {
  display: flex;
  gap: 8px;
  align-items: center;
  justify-content: space-between;
  min-height: 34px;
  padding: 4px 8px;
  margin-bottom: 2px;
  font-size: 12.5px;
  color: var(--lr-ink);
  cursor: grab;
  background: var(--lr-surface);
  border: 1px solid transparent;
  border-radius: 8px;
}

.assign-item:hover {
  border-color: var(--lr-line-strong);
}

.assign-item.is-assigned {
  background: var(--lr-surface-2);
}

.assign-name {
  display: flex;
  gap: 6px;
  align-items: center;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.assign-type {
  flex: 0 0 auto;
  padding: 0 6px;
  font-size: 10px;
  line-height: 16px;
  color: var(--lr-ink-3);
  background: var(--lr-surface-soft);
  border-radius: 4px;
}

.assign-add {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 22px;
  height: 22px;
  color: var(--lr-primary);
  cursor: pointer;
  background: var(--lr-primary-soft);
  border: 0;
  border-radius: 7px;
}

.assign-add.is-remove {
  color: var(--lr-danger);
  background: rgb(229 72 77 / 10%);
}

:global(.assign-ghost) {
  padding: 6px 10px;
  font-size: 12.5px;
  color: var(--lr-primary);
  background: var(--lr-surface);
  border: 1px solid rgb(79 70 229 / 35%);
  border-radius: 8px;
  box-shadow: 0 14px 30px -18px rgb(20 23 42 / 45%);
  opacity: 1 !important;
}

.assign-foot {
  display: flex;
  align-items: center;
  width: 100%;
}
</style>
