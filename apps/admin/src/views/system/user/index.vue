<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { Refresh, Search, SwitchButton } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import {
  getUserList,
  getRoleList,
  getRoleIds,
  assignUserRoles,
  updateUserStatus,
  getUserIdentities,
  forceUnbindIdentity,
  mergeUsers,
  type SystemUserVO,
  type RoleVO,
  type IdentityVO
} from "@/api/system";

defineOptions({ name: "UserManage" });

const loading = ref(false);
const error = ref("");
const rows = ref<SystemUserVO[]>([]);
const total = ref(0);
const current = ref(1);
const size = ref(10);
const query = reactive({
  keyword: "",
  status: "" as number | ""
});

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const {
      code,
      data,
      message: msg
    } = await getUserList({
      currentPage: current.value,
      pageSize: size.value,
      keyword: query.keyword.trim() || undefined,
      status: query.status === "" ? undefined : Number(query.status)
    });
    if (code === 0) {
      rows.value = data.list ?? [];
      total.value = Number(data.total ?? 0);
    } else {
      error.value = msg || "加载失败";
    }
  } catch (e: any) {
    error.value = userFacingError(e?.message, "加载失败，请稍后重试");
  } finally {
    loading.value = false;
  }
}

function search() {
  current.value = 1;
  load();
}

function reset() {
  query.keyword = "";
  query.status = "";
  search();
}

function pageChange(page: number) {
  current.value = page;
  load();
}

function sizeChange(pageSize: number) {
  size.value = pageSize;
  current.value = 1;
  load();
}

// ==================== 角色分配 ====================

const roleDialog = ref(false);
const roleSaving = ref(false);
const roleTarget = ref<SystemUserVO | null>(null);
const roles = ref<RoleVO[]>([]);
const selectedRoleIds = ref<Array<number | string>>([]);

async function openRoles(user: any) {
  roleTarget.value = user;
  roleDialog.value = true;
  selectedRoleIds.value = [];
  if (!roles.value.length) {
    const { data } = await getRoleList();
    roles.value = data ?? [];
  }
  const { code, data } = await getRoleIds(user.id);
  if (code === 0) selectedRoleIds.value = data ?? [];
}

async function saveRoles() {
  if (!roleTarget.value) return;
  roleSaving.value = true;
  try {
    const { code, message: msg } = await assignUserRoles(
      roleTarget.value.id,
      selectedRoleIds.value
    );
    if (code === 0) {
      message("角色已更新", { type: "success" });
      roleDialog.value = false;
      load();
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    roleSaving.value = false;
  }
}

// ==================== 身份绑定 ====================

const identityDialog = ref(false);
const identityLoading = ref(false);
const identityTarget = ref<SystemUserVO | null>(null);
const identities = ref<IdentityVO[]>([]);

async function openIdentities(user: any) {
  identityTarget.value = user;
  identityDialog.value = true;
  identityLoading.value = true;
  try {
    const { code, data } = await getUserIdentities(user.id);
    if (code === 0) identities.value = data ?? [];
  } finally {
    identityLoading.value = false;
  }
}

async function unbind(item: IdentityVO) {
  if (!identityTarget.value) return;
  const ok = await confirmAction(
    `解绑 ${item.platformName || item.provider} 账号后，对方将无法再用该方式登录。`,
    "强制解绑",
    "解绑"
  );
  if (!ok) return;
  const { code } = await forceUnbindIdentity(
    identityTarget.value.id,
    item.id as number | string
  );
  if (code === 0) {
    message("已解绑", { type: "success" });
    openIdentities(identityTarget.value);
  }
}

// ==================== 状态 ====================

async function toggleStatus(user: any) {
  const enabled = Number(user.status) === 1;
  const ok = await confirmAction(
    enabled
      ? `禁用后，${user.nickname || user.id} 将无法登录。`
      : `启用后，${user.nickname || user.id} 可以正常登录。`,
    enabled ? "禁用账号" : "启用账号",
    enabled ? "禁用" : "启用"
  );
  if (!ok) return;
  const { code } = await updateUserStatus(user.id, enabled ? 0 : 1);
  if (code === 0) {
    message(enabled ? "已禁用" : "已启用", { type: "success" });
    load();
  }
}

// ==================== 合并 ====================

const mergeDialog = ref(false);
const mergeSaving = ref(false);
const mergeForm = reactive({ sourceUserId: "", targetUserId: "" });

function openMerge() {
  mergeForm.sourceUserId = "";
  mergeForm.targetUserId = "";
  mergeDialog.value = true;
}

async function submitMerge() {
  if (!mergeForm.sourceUserId.trim() || !mergeForm.targetUserId.trim()) {
    message("请填写源账号与目标账号 ID", { type: "warning" });
    return;
  }
  if (mergeForm.sourceUserId.trim() === mergeForm.targetUserId.trim()) {
    message("源账号与目标账号不能相同", { type: "warning" });
    return;
  }
  const ok = await confirmAction(
    "合并会把源账号的业务数据迁移到目标账号，并禁用源账号；此操作不可撤销。",
    "合并账号",
    "确认合并"
  );
  if (!ok) return;
  mergeSaving.value = true;
  try {
    const { code, message: msg } = await mergeUsers(
      mergeForm.sourceUserId.trim(),
      mergeForm.targetUserId.trim()
    );
    if (code === 0) {
      message("账号已合并", { type: "success" });
      mergeDialog.value = false;
      load();
    } else {
      message(userFacingError(msg, "合并失败，请稍后重试"), { type: "error" });
    }
  } finally {
    mergeSaving.value = false;
  }
}

onMounted(load);
</script>

<template>
  <LrPage
    title="用户管理"
    description="管理账号与角色；普通用户登录后只会看到自己的个人页面。"
    accent="var(--lr-system)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <el-input
          v-model="query.keyword"
          placeholder="昵称或账号 ID"
          clearable
          style="width: 200px"
          @keyup.enter="search"
        />
        <el-select
          v-model="query.status"
          placeholder="状态"
          clearable
          style="width: 120px"
        >
          <el-option label="启用" :value="1" />
          <el-option label="禁用" :value="0" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search"
          >查询</el-button
        >
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px"
          >共 {{ total }} 个</span
        >
        <el-button
          v-perms="'system:user:merge'"
          :icon="SwitchButton"
          @click="openMerge"
        >
          合并账号
        </el-button>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="rows">
          <template #empty>
            <LrEmpty
              title="没有匹配的账号"
              description="换一个关键词或状态试试。"
            />
          </template>
          <el-table-column label="账号" min-width="220">
            <template #default="{ row }">
              <div class="lr-row lr-gap-10">
                <span class="lr-avatar" style="width: 32px; height: 32px">
                  <img
                    v-if="row.avatarPath"
                    :src="resolveImage(row.avatarPath)"
                    alt=""
                  />
                  <span v-else>{{ (row.nickname || "?").slice(0, 1) }}</span>
                </span>
                <span style="min-width: 0">
                  <span
                    class="lr-strong"
                    style="display: block; font-size: 13.5px"
                  >
                    {{ row.nickname || "未命名账号" }}
                  </span>
                  <span
                    class="lr-muted lr-num"
                    style="display: block; font-size: 11px"
                  >
                    ID {{ row.id }}
                  </span>
                </span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="角色" min-width="160">
            <template #default="{ row }">
              <div
                v-if="row.roles?.length"
                style="display: flex; flex-wrap: wrap; gap: 4px"
              >
                <span
                  v-for="role in row.roles"
                  :key="role"
                  class="lr-chip"
                  :style="{
                    '--chip-color':
                      role === 'admin'
                        ? '#4f46e5'
                        : role === 'editor'
                          ? '#0e9f6e'
                          : '#5b6072',
                    '--chip-bg':
                      role === 'admin'
                        ? 'rgb(79 70 229 / 10%)'
                        : role === 'editor'
                          ? 'rgb(14 159 110 / 10%)'
                          : 'var(--lr-surface-soft)'
                  }"
                >
                  {{ role }}
                </span>
              </div>
              <span v-else class="lr-muted">未分配</span>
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
                {{ Number(row.status) === 1 ? "启用" : "禁用" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="注册时间" width="160">
            <template #default="{ row }">
              <span class="lr-muted lr-num" style="font-size: 12px">
                {{ formatDateTime(row.createdAt) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'system:user:assign-role'"
                link
                type="primary"
                @click="openRoles(row)"
              >
                分配角色
              </el-button>
              <el-button link @click="openIdentities(row)">身份</el-button>
              <el-button
                v-perms="'system:user:status'"
                link
                :type="Number(row.status) === 1 ? 'danger' : 'success'"
                @click="toggleStatus(row)"
              >
                {{ Number(row.status) === 1 ? "禁用" : "启用" }}
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div style="display: flex; justify-content: flex-end; padding: 0 14px">
        <el-pagination
          :current-page="current"
          :page-size="size"
          :total="total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="pageChange"
          @size-change="sizeChange"
        />
      </div>
      <p
        v-if="error"
        style="padding: 0 16px 14px; font-size: 12px; color: var(--lr-danger)"
      >
        {{ error }}
      </p>
    </section>

    <el-dialog v-model="roleDialog" title="分配角色" width="440px">
      <p class="lr-muted" style="margin: 0 0 14px; font-size: 12.5px">
        账号：{{ roleTarget?.nickname || roleTarget?.id }}。用户角色看到 C
        端形态， 编辑者与管理员看到管理台形态。
      </p>
      <el-checkbox-group
        v-model="selectedRoleIds"
        style="display: flex; flex-direction: column; gap: 10px"
      >
        <el-checkbox
          v-for="role in roles"
          :key="role.id"
          :value="role.id"
          style="height: auto"
        >
          <span class="lr-strong">{{ role.label }}</span>
          <span class="lr-muted" style="margin-left: 8px; font-size: 12px">
            {{ role.name }}
          </span>
          <span
            v-if="role.remark"
            class="lr-muted"
            style="display: block; font-size: 11.5px"
          >
            {{ role.remark }}
          </span>
        </el-checkbox>
      </el-checkbox-group>
      <template #footer>
        <el-button @click="roleDialog = false">取消</el-button>
        <el-button type="primary" :loading="roleSaving" @click="saveRoles">
          保存角色
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="identityDialog" title="第三方身份绑定" width="460px">
      <div v-loading="identityLoading">
        <div v-if="!identities.length" class="lr-empty" style="padding: 28px 0">
          <div class="lr-empty-title">没有第三方绑定</div>
          <div class="lr-empty-desc">账号只使用密码或手机号登录。</div>
        </div>
        <div
          v-for="item in identities"
          :key="String(item.id)"
          class="lr-row"
          style="
            justify-content: space-between;
            padding: 10px 0;
            border-bottom: 1px solid var(--lr-line);
          "
        >
          <div>
            <div class="lr-strong" style="font-size: 13px">
              {{ item.platformName || item.provider }}
            </div>
            <div class="lr-muted" style="margin-top: 2px; font-size: 11.5px">
              {{ item.nickname || "—" }} · {{ formatDateTime(item.boundAt) }}
            </div>
          </div>
          <el-button link type="danger" @click="unbind(item)">解绑</el-button>
        </div>
      </div>
    </el-dialog>

    <el-dialog v-model="mergeDialog" title="合并账号" width="440px">
      <p
        class="lr-muted"
        style="margin: 0 0 14px; font-size: 12.5px; line-height: 1.7"
      >
        把源账号的全部业务数据迁移到目标账号，并禁用源账号。用于处理历史重复账号。
      </p>
      <el-form label-position="top">
        <el-form-item label="源账号 ID（将被禁用）" required>
          <el-input v-model="mergeForm.sourceUserId" placeholder="例如 10001" />
        </el-form-item>
        <el-form-item label="目标账号 ID（保留）" required>
          <el-input v-model="mergeForm.targetUserId" placeholder="例如 10002" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="mergeDialog = false">取消</el-button>
        <el-button type="danger" :loading="mergeSaving" @click="submitMerge">
          确认合并
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>
