<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { Refresh, Search, SwitchButton } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import LrPage from "@/components/lr/LrPage.vue";
import LrTable from "@/components/lr/LrTable.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import {
  getUserList,
  getMenuList,
  getAccountMenuIds,
  assignAccountMenus,
  setUserAdmin,
  updateUserStatus,
  getUserIdentities,
  forceUnbindIdentity,
  mergeUsers,
  type SystemUserVO,
  type MenuVO,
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
  status: "" as number | "",
  includeMerged: false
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
      status: query.status === "" ? undefined : Number(query.status),
      includeMerged: query.includeMerged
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
  query.includeMerged = false;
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

// ==================== 管理员提权 ====================

async function toggleAdmin(user: SystemUserVO) {
  const promoting = !user.isAdmin;
  const ok = await confirmAction(
    promoting
      ? `将 ${user.nickname || user.id} 设为系统管理员？管理员可见全部菜单与系统管理功能。`
      : `取消 ${user.nickname || user.id} 的系统管理员身份？取消后仅可见被分配的菜单。`,
    promoting ? "设为管理员" : "取消管理员",
    promoting ? "设为管理员" : "取消"
  );
  if (!ok) return;
  const { code, message: msg } = await setUserAdmin(user.id, promoting);
  if (code === 0) {
    message(promoting ? "已设为管理员" : "已取消管理员", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "操作失败，请稍后重试"), { type: "error" });
  }
}

// ==================== 菜单分配 ====================

const menuDialog = ref(false);
const menuSaving = ref(false);
const menuTarget = ref<SystemUserVO | null>(null);
const menuTree = ref<MenuVO[]>([]);
const menuLoading = ref(false);
const checkedMenuIds = ref<Array<number>>([]);

async function openMenus(user: SystemUserVO) {
  menuTarget.value = user;
  menuDialog.value = true;
  menuLoading.value = true;
  checkedMenuIds.value = [];
  try {
    if (!menuTree.value.length) {
      const { data } = await getMenuList();
      // 只提供管理台菜单（C 端菜单默认全量可见，无需分配）
      menuTree.value = (data ?? []).filter(
        m => !(m.meta && (m.meta as any).layout === "user") && m.menuType !== 3
      );
    }
    const { code, data } = await getAccountMenuIds(user.id);
    if (code === 0) checkedMenuIds.value = (data ?? []).map(Number);
  } finally {
    menuLoading.value = false;
  }
}

async function saveMenus() {
  if (!menuTarget.value) return;
  // el-tree 的 checked 只有叶子；勾选父目录时要带上 halfChecked，否则空目录会被剪掉
  const treeRef = menuTreeRef.value as any;
  const checked = [
    ...treeRef.getCheckedKeys(),
    ...treeRef.getHalfCheckedKeys()
  ];
  menuSaving.value = true;
  try {
    const { code, message: msg } = await assignAccountMenus(
      menuTarget.value.id,
      checked
    );
    if (code === 0) {
      message("菜单已更新", { type: "success" });
      menuDialog.value = false;
      load();
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    menuSaving.value = false;
  }
}

const menuTreeRef = ref();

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
  <LrPage>
    <section class="lr-surface">
      <LrTable :data="rows" :loading="loading">
        <template #toolbar>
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
          <el-checkbox
            v-model="query.includeMerged"
            style="margin-right: 4px"
            @change="search"
          >
            <span class="lr-muted" style="font-size: 12px">显示已合并</span>
          </el-checkbox>
          <span class="lr-muted lr-num" style="font-size: 12px"
            >共 {{ total }} 个</span
          >
          <el-button :icon="SwitchButton" @click="openMerge">
            合并账号
          </el-button>
        </template>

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
                <span
                  v-if="row.mergedIntoAccountId"
                  class="lr-chip"
                  style="
                    margin-top: 3px;
                    --chip-color: #b25b09;
                    --chip-bg: rgb(178 91 9 / 10%);
                  "
                >
                  已合并入 #{{ row.mergedIntoAccountId }}
                </span>
              </span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="身份" min-width="160">
          <template #default="{ row }">
            <span
              v-if="row.isAdmin"
              class="lr-chip"
              :style="{
                '--chip-color': '#4f46e5',
                '--chip-bg': 'rgb(79 70 229 / 10%)'
              }"
            >
              系统管理员
            </span>
            <span v-else class="lr-chip" style="--chip-color: #5b6072">
              普通用户
            </span>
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
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openMenus(row as any)">
              分配菜单
            </el-button>
            <el-button link @click="toggleAdmin(row as any)">
              {{ row.isAdmin ? "取消管理员" : "设为管理员" }}
            </el-button>
            <el-button link @click="openIdentities(row)">身份</el-button>
            <el-button
              link
              :type="Number(row.status) === 1 ? 'danger' : 'success'"
              @click="toggleStatus(row)"
            >
              {{ Number(row.status) === 1 ? "禁用" : "启用" }}
            </el-button>
          </template>
        </el-table-column>

        <template #pagination>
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
        </template>
      </LrTable>
      <p
        v-if="error"
        style="padding: 0 16px 14px; font-size: 12px; color: var(--lr-danger)"
      >
        {{ error }}
      </p>
    </section>

    <el-dialog v-model="menuDialog" title="分配管理台菜单" width="460px">
      <p class="lr-muted" style="margin: 0 0 14px; font-size: 12.5px">
        账号：{{ menuTarget?.nickname || menuTarget?.id }}。普通用户始终可见 C
        端页面； 这里勾选的是其可进入的管理台页面，管理员账号无需分配。
      </p>
      <div v-loading="menuLoading" style="max-height: 420px; overflow: auto">
        <el-tree
          ref="menuTreeRef"
          :data="menuTree"
          node-key="id"
          show-checkbox
          default-expand-all
          :props="{ label: 'name', children: 'children' }"
        />
      </div>
      <template #footer>
        <el-button @click="menuDialog = false">取消</el-button>
        <el-button type="primary" :loading="menuSaving" @click="saveMenus">
          保存菜单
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
