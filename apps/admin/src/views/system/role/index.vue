<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { Plus } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import MenuAssignDialog from "./components/MenuAssignDialog.vue";
import { getRoleList, saveRole, deleteRole, type RoleVO } from "@/api/system";

defineOptions({ name: "RoleManage" });

const loading = ref(false);
const roles = ref<RoleVO[]>([]);
const BUILTIN = ["admin", "editor", "user"];

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getRoleList();
    if (code === 0) roles.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

const dialogVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string | number,
  name: "",
  label: "",
  remark: "",
  status: 1
});

function openCreate() {
  isEdit.value = false;
  form.id = "";
  form.name = "";
  form.label = "";
  form.remark = "";
  form.status = 1;
  dialogVisible.value = true;
}

function openEdit(role: any) {
  isEdit.value = true;
  form.id = role.id;
  form.name = role.name;
  form.label = role.label;
  form.remark = role.remark ?? "";
  form.status = Number(role.status ?? 1);
  dialogVisible.value = true;
}

async function save() {
  if (!form.name.trim() || !form.label.trim()) {
    message("请填写角色标识与显示名", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const { code, message: msg } = await saveRole({
      id: form.id || undefined,
      name: form.name.trim(),
      label: form.label.trim(),
      remark: form.remark || undefined,
      status: form.status
    } as Partial<RoleVO>);
    if (code === 0) {
      message(isEdit.value ? "角色已更新" : "角色已创建", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

async function remove(role: any) {
  if (BUILTIN.includes(role.name)) {
    message("内置角色不能删除", { type: "warning" });
    return;
  }
  const ok = await confirmAction(
    `删除角色「${role.label}」会移除它与菜单、账号的关联。`,
    "删除角色",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteRole(role.id);
  if (code === 0) {
    message("角色已删除", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

const assignVisible = ref(false);
const assignRole = ref<RoleVO | null>(null);

function openAssign(role: any) {
  assignRole.value = role;
  assignVisible.value = true;
}

function roleTone(name: string) {
  if (name === "admin") return { color: "#4f46e5", bg: "rgb(79 70 229 / 10%)" };
  if (name === "editor")
    return { color: "#0e9f6e", bg: "rgb(14 159 110 / 10%)" };
  if (name === "user")
    return { color: "#5b6072", bg: "var(--lr-surface-soft)" };
  return { color: "#8b5cf6", bg: "rgb(139 92 246 / 10%)" };
}

onMounted(load);
</script>

<template>
  <LrPage
    title="角色管理"
    description="角色决定登录后看到哪套形态与哪些菜单；菜单分配支持拖拽。"
    accent="var(--lr-system)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <span class="lr-strong" style="font-size: 13px">全部角色</span>
        <span class="lr-muted lr-num" style="font-size: 12px"
          >{{ roles.length }} 个</span
        >
        <span class="lr-toolbar-spacer" />
        <el-button
          v-perms="'system:role:save'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建角色
        </el-button>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="roles">
          <template #empty>
            <LrEmpty
              title="还没有角色"
              description="创建角色后，把菜单拖给它，再把角色分配给账号。"
            />
          </template>
          <el-table-column label="角色" min-width="220">
            <template #default="{ row }">
              <span class="lr-row lr-gap-10">
                <span
                  class="lr-chip"
                  :style="{
                    '--chip-color': roleTone(row.name).color,
                    '--chip-bg': roleTone(row.name).bg
                  }"
                >
                  {{ row.label }}
                </span>
                <span class="lr-muted lr-num" style="font-size: 11.5px">
                  {{ row.name }}
                </span>
                <span
                  v-if="BUILTIN.includes(row.name)"
                  class="lr-muted"
                  style="font-size: 10.5px"
                >
                  内置
                </span>
              </span>
            </template>
          </el-table-column>
          <el-table-column label="说明" min-width="260" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="lr-muted">{{ row.remark || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <span
                class="lr-chip"
                :style="{
                  '--chip-color':
                    Number(row.status) === 1 ? '#0e9f6e' : '#e5484d',
                  '--chip-bg':
                    Number(row.status) === 1
                      ? 'rgb(14 159 110 / 10%)'
                      : 'rgb(229 72 77 / 10%)'
                }"
              >
                {{ Number(row.status) === 1 ? "启用" : "停用" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="创建时间" width="160">
            <template #default="{ row }">
              <span class="lr-muted lr-num" style="font-size: 12px">
                {{ formatDateTime(row.createdAt) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'system:role:assign'"
                link
                type="primary"
                @click="openAssign(row)"
              >
                分配菜单
              </el-button>
              <el-button
                v-perms="'system:role:save'"
                link
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-perms="'system:role:delete'"
                link
                type="danger"
                :disabled="BUILTIN.includes(row.name)"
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
      :title="isEdit ? '编辑角色' : '新建角色'"
      width="460px"
    >
      <el-form label-position="top">
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="角色标识" required>
            <el-input
              v-model="form.name"
              :disabled="isEdit && BUILTIN.includes(form.name)"
              placeholder="例如 viewer"
              maxlength="30"
            />
          </el-form-item>
          <el-form-item label="显示名" required>
            <el-input
              v-model="form.label"
              placeholder="例如 只读成员"
              maxlength="30"
            />
          </el-form-item>
        </div>
        <el-form-item label="说明">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="120"
            placeholder="这个角色能做什么"
          />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "创建角色" }}
        </el-button>
      </template>
    </el-dialog>

    <MenuAssignDialog
      v-model="assignVisible"
      :role="assignRole"
      @saved="load"
    />
  </LrPage>
</template>
