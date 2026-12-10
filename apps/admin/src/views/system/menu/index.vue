<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { Plus, Refresh } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getMenuList,
  saveMenu,
  deleteMenu,
  type MenuVO,
  type MenuType
} from "@/api/system";

defineOptions({ name: "MenuManage" });

type TreeNode = MenuVO & { children?: TreeNode[] };

const loading = ref(false);
const menus = ref<MenuVO[]>([]);

const TYPE_LABELS: Record<number, string> = {
  1: "目录",
  2: "页面",
  3: "按钮"
};

function sortNodes(list: TreeNode[]): TreeNode[] {
  return list.sort(
    (a, b) =>
      Number(a.meta?.rank ?? 0) - Number(b.meta?.rank ?? 0) ||
      String(a.id).localeCompare(String(b.id))
  );
}

function buildTree(source: MenuVO[]): TreeNode[] {
  const map = new Map<string, TreeNode>();
  source.forEach(item => map.set(String(item.id), { ...item, children: [] }));
  const roots: TreeNode[] = [];
  map.forEach(node => {
    const parentKey = node.parentId == null ? "" : String(node.parentId);
    const parent = parentKey ? map.get(parentKey) : undefined;
    if (parent) parent.children!.push(node);
    else roots.push(node);
  });
  const sortRecursive = (list: TreeNode[]) => {
    sortNodes(list);
    list.forEach(node => node.children?.length && sortRecursive(node.children));
  };
  sortRecursive(roots);
  return roots;
}

const tree = computed(() => buildTree(menus.value));

const parentTree = computed(() => [
  {
    id: "",
    label: "顶级菜单",
    children: tree.value.map(toParentNode)
  }
]);

function toParentNode(node: TreeNode): any {
  return {
    id: String(node.id),
    label: `${node.meta?.title || node.name}（${TYPE_LABELS[node.menuType] || node.menuType}）`,
    disabled: node.menuType === 3,
    children: (node.children ?? []).map(toParentNode)
  };
}

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getMenuList();
    if (code === 0) menus.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

const dialogVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const editingMeta = ref<Record<string, any> | null>(null);
const form = reactive({
  id: "" as string | number,
  parentId: "",
  menuType: 2 as MenuType,
  name: "",
  title: "",
  path: "",
  component: "",
  redirect: "",
  icon: "",
  rank: 0,
  showLink: true,
  keepAlive: false,
  status: 1
});

function resetForm() {
  form.id = "";
  form.parentId = "";
  form.menuType = 2;
  form.name = "";
  form.title = "";
  form.path = "";
  form.component = "";
  form.redirect = "";
  form.icon = "";
  form.rank = 0;
  form.showLink = true;
  form.keepAlive = false;
  form.status = 1;
  editingMeta.value = null;
}

function openCreate(parent?: any) {
  isEdit.value = false;
  resetForm();
  form.parentId = parent ? String(parent.id) : "";
  if (parent?.menuType === 1) form.menuType = 2;
  dialogVisible.value = true;
}

function openEdit(row: any) {
  isEdit.value = true;
  editingMeta.value = row.meta ?? null;
  form.id = row.id;
  form.parentId = row.parentId == null ? "" : String(row.parentId);
  form.menuType = row.menuType;
  form.name = row.name;
  form.title = String(row.meta?.title ?? "");
  form.path = row.path ?? "";
  form.component = row.component ?? "";
  form.redirect = row.redirect ?? "";
  form.icon = String(row.meta?.icon ?? "");
  form.rank = Number(row.meta?.rank ?? 0);
  form.showLink = row.meta?.showLink !== false;
  form.keepAlive = row.meta?.keepAlive === true;
  form.status = Number(row.status ?? 1);
  dialogVisible.value = true;
}

function isSelfOrDescendant(candidateId: string): boolean {
  let current = menus.value.find(
    item => String(item.id) === String(candidateId)
  );
  let guard = 0;
  while (current && guard++ < 32) {
    if (String(current.id) === String(form.id)) return true;
    const parentId = current.parentId;
    current =
      parentId == null
        ? undefined
        : menus.value.find(item => String(item.id) === String(parentId));
  }
  return false;
}

async function save() {
  if (!form.name.trim() || !form.title.trim()) {
    message("请填写路由标识与显示名", { type: "warning" });
    return;
  }
  if (form.menuType !== 3 && !form.path.trim()) {
    message("目录与页面必须填写路由路径", { type: "warning" });
    return;
  }
  if (form.menuType === 2 && !form.component.trim()) {
    message("页面必须填写组件路径", { type: "warning" });
    return;
  }
  if (form.parentId && isSelfOrDescendant(form.parentId)) {
    message("上级菜单不能是自身或其子级", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const meta: Record<string, any> = { ...(editingMeta.value ?? {}) };
    // 旧数据里的 roles 不再参与过滤，保存时清掉，避免误导
    delete meta.roles;
    meta.title = form.title.trim();
    meta.rank = Number(form.rank) || 0;
    if (form.menuType === 3) {
      meta.showLink = false;
      delete meta.icon;
      delete meta.keepAlive;
      delete meta.layout;
    } else {
      meta.showLink = form.showLink;
      if (form.icon.trim()) meta.icon = form.icon.trim();
      else delete meta.icon;
      if (form.menuType === 2) meta.keepAlive = form.keepAlive;
      else delete meta.keepAlive;
    }

    const payload: Partial<MenuVO> = {
      id: form.id || undefined,
      parentId: form.parentId ? form.parentId : null,
      name: form.name.trim(),
      menuType: form.menuType,
      status: Number(form.status),
      path:
        form.menuType === 3
          ? form.path.trim() || `#${form.name.trim()}`
          : form.path.trim(),
      component: form.menuType === 2 ? form.component.trim() : null,
      redirect: form.menuType === 1 ? form.redirect.trim() || null : null,
      meta
    };
    const { code, message: msg } = await saveMenu(payload);
    if (code === 0) {
      message(isEdit.value ? "菜单已更新" : "菜单已创建", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

async function remove(row: any) {
  const node = (tree.value.flatMap(flatten) as TreeNode[]).find(
    item => String(item.id) === String(row.id)
  );
  if (node?.children?.length) {
    message("请先删除该菜单下的子项", { type: "warning" });
    return;
  }
  const ok = await confirmAction(
    `删除「${row.meta?.title || row.name}」会同时移除它与角色的关联。`,
    "删除菜单",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteMenu(row.id);
  if (code === 0) {
    message("菜单已删除", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

function flatten(node: TreeNode): TreeNode[] {
  return [node, ...(node.children ?? []).flatMap(flatten)];
}

onMounted(load);
</script>

<template>
  <LrPage
    title="菜单管理"
    description="菜单决定每个角色登录后看到什么；按钮类型即按钮权限码，供 v-perms 与后端权限下发使用。"
    accent="var(--lr-system)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <span class="lr-muted" style="font-size: 12px">
          共 {{ menus.length }} 项，其中按钮
          {{ menus.filter(item => item.menuType === 3).length }} 个
        </span>
        <span class="lr-toolbar-spacer" />
        <el-button :icon="Refresh" :loading="loading" @click="load"
          >刷新</el-button
        >
        <el-button
          v-perms="'system:menu:save'"
          type="primary"
          :icon="Plus"
          @click="openCreate()"
        >
          新建菜单
        </el-button>
      </div>

      <div class="lr-table-wrap">
        <el-table
          v-loading="loading"
          :data="tree"
          row-key="id"
          default-expand-all
          :tree-props="{ children: 'children' }"
        >
          <template #empty>
            <LrEmpty
              title="还没有菜单"
              description="先建目录，再建页面；按钮挂在页面下作为权限码。"
            />
          </template>
          <el-table-column label="名称" min-width="240">
            <template #default="{ row }">
              <span class="lr-row lr-gap-10">
                <LrIcon
                  v-if="row.menuType !== 3"
                  :name="row.meta?.icon || 'ep:document'"
                  :size="15"
                />
                <span class="lr-strong" style="font-size: 13.5px">
                  {{ row.meta?.title || row.name }}
                </span>
                <span class="lr-muted" style="font-size: 11px">{{
                  row.name
                }}</span>
              </span>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="86">
            <template #default="{ row }">
              <span
                class="lr-chip"
                :style="{
                  '--chip-color':
                    row.menuType === 3
                      ? '#8b5cf6'
                      : row.menuType === 1
                        ? '#64748b'
                        : '#4f46e5',
                  '--chip-bg':
                    row.menuType === 3
                      ? 'rgb(139 92 246 / 10%)'
                      : row.menuType === 1
                        ? 'rgb(100 116 139 / 10%)'
                        : 'rgb(79 70 229 / 10%)'
                }"
              >
                {{ TYPE_LABELS[row.menuType] || row.menuType }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="路由" min-width="170">
            <template #default="{ row }">
              <span class="lr-muted lr-num" style="font-size: 12px">{{
                row.path
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="组件" min-width="230">
            <template #default="{ row }">
              <span class="lr-muted" style="font-size: 12px">{{
                row.component || "—"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="排序" width="76" align="right">
            <template #default="{ row }">
              <span class="lr-muted lr-num">{{ row.meta?.rank ?? 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="82">
            <template #default="{ row }">
              <span class="lr-muted">{{
                Number(row.status) === 1 ? "启用" : "停用"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="190" fixed="right">
            <template #default="{ row }">
              <el-button
                v-if="row.menuType !== 3"
                v-perms="'system:menu:save'"
                link
                type="primary"
                @click="openCreate(row)"
              >
                加子项
              </el-button>
              <el-button
                v-perms="'system:menu:save'"
                link
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-perms="'system:menu:delete'"
                link
                type="danger"
                @click="remove(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑菜单' : '新建菜单'"
      width="640px"
      top="7vh"
    >
      <el-form label-position="top">
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="上级菜单">
            <el-tree-select
              v-model="form.parentId"
              :data="parentTree"
              :props="{ label: 'label', children: 'children' }"
              node-key="id"
              check-strictly
              default-expand-all
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="类型">
            <el-radio-group v-model="form.menuType">
              <el-radio-button :value="1">目录</el-radio-button>
              <el-radio-button :value="2">页面</el-radio-button>
              <el-radio-button :value="3">按钮</el-radio-button>
            </el-radio-group>
          </el-form-item>
        </div>

        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item
            :label="form.menuType === 3 ? '权限码（路由标识）' : '路由标识'"
          >
            <el-input
              v-model="form.name"
              :placeholder="
                form.menuType === 3 ? '例如 diary:delete' : '例如 DiaryList'
              "
            />
          </el-form-item>
          <el-form-item label="显示名">
            <el-input v-model="form.title" placeholder="菜单上显示的中文名" />
          </el-form-item>
        </div>

        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item
            :label="form.menuType === 3 ? '路径（可留空自动生成）' : '路由路径'"
          >
            <el-input v-model="form.path" placeholder="/diary/list" />
          </el-form-item>
          <el-form-item label="排序（越小越靠前）">
            <el-input-number
              v-model="form.rank"
              :min="0"
              :max="999"
              style="width: 100%"
            />
          </el-form-item>
        </div>

        <el-form-item v-if="form.menuType === 2" label="组件路径">
          <el-input
            v-model="form.component"
            placeholder="business/diary/index（相对 src/views）"
          />
        </el-form-item>
        <el-form-item v-if="form.menuType === 1" label="默认跳转">
          <el-input v-model="form.redirect" placeholder="/diary/list" />
        </el-form-item>
        <el-form-item v-if="form.menuType !== 3" label="图标">
          <el-input v-model="form.icon" placeholder="ep:notebook" />
        </el-form-item>

        <div style="display: flex; gap: 28px; align-items: center">
          <el-form-item v-if="form.menuType !== 3" label="显示在菜单">
            <el-switch v-model="form.showLink" />
          </el-form-item>
          <el-form-item v-if="form.menuType === 2" label="页面缓存">
            <el-switch v-model="form.keepAlive" />
          </el-form-item>
          <el-form-item label="启用">
            <el-switch
              v-model="form.status"
              :active-value="1"
              :inactive-value="0"
            />
          </el-form-item>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "创建菜单" }}
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>
