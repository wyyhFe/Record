<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { Refresh } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime, resourceLabel } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminRecycleBin,
  restoreAdminRecycle,
  forceDeleteAdminRecycle,
  type RecycleItemVO
} from "@/api/admin";
import { useUserStoreHook } from "@/store/modules/user";

defineOptions({ name: "RecycleBin" });

const userStore = useUserStoreHook();
const accountId = ref<string>(
  userStore.accountId ? String(userStore.accountId) : ""
);
const rows = ref<RecycleItemVO[]>([]);
const loading = ref(false);
const error = ref("");

const diaryCount = computed(
  () => rows.value.filter(row => Number(row.resourceType) === 1).length
);
const ledgerCount = computed(
  () => rows.value.filter(row => Number(row.resourceType) === 2).length
);

async function load() {
  if (!accountId.value) {
    rows.value = [];
    return;
  }
  loading.value = true;
  error.value = "";
  try {
    const {
      code,
      data,
      message: msg
    } = await getAdminRecycleBin(accountId.value);
    if (code === 0) rows.value = data ?? [];
    else error.value = msg || "加载失败";
  } catch (e: any) {
    error.value = userFacingError(e?.message, "加载失败，请稍后重试");
  } finally {
    loading.value = false;
  }
}

watch(accountId, load, { immediate: true });

async function restore(row: any) {
  const ok = await confirmAction(
    `恢复${resourceLabel(row.resourceType)}《${row.title || row.resourceId}》？`,
    "恢复内容",
    "恢复"
  );
  if (!ok) return;
  const { code, message: msg } = await restoreAdminRecycle(
    accountId.value,
    row.id
  );
  if (code === 0) {
    message("已恢复", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "恢复失败，请稍后重试"), { type: "error" });
  }
}

async function forceDelete(row: any) {
  const ok = await confirmAction(
    `彻底删除后无法找回：${resourceLabel(row.resourceType)}《${row.title || row.resourceId}》。`,
    "彻底删除",
    "彻底删除"
  );
  if (!ok) return;
  const { code, message: msg } = await forceDeleteAdminRecycle(
    accountId.value,
    row.id
  );
  if (code === 0) {
    message("已彻底删除", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

onMounted(load);
</script>

<template>
  <LrPage
    title="回收站"
    description="日记与记账流水删除后暂存于此；到期后系统清理，恢复后回到原列表。"
    accent="var(--lr-system)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px">
          日记 {{ diaryCount }} · 流水 {{ ledgerCount }}
        </span>
        <el-button :icon="Refresh" :loading="loading" @click="load">
          刷新
        </el-button>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="rows">
          <template #empty>
            <LrEmpty
              title="回收站是空的"
              description="被删除的日记与流水会先来到这里，再决定恢复还是彻底删除。"
            />
          </template>
          <el-table-column label="类型" width="100">
            <template #default="{ row }">
              <span
                class="lr-chip"
                :style="{
                  '--chip-color':
                    Number(row.resourceType) === 1 ? '#4f46e5' : '#10b981',
                  '--chip-bg':
                    Number(row.resourceType) === 1
                      ? 'rgb(79 70 229 / 10%)'
                      : 'rgb(16 185 129 / 10%)'
                }"
              >
                {{ resourceLabel(row.resourceType) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="内容" min-width="280">
            <template #default="{ row }">
              <div class="lr-strong" style="font-size: 13.5px">
                {{ row.title || `#${row.resourceId}` }}
              </div>
              <div
                v-if="row.subtitle"
                class="lr-muted"
                style="margin-top: 2px; font-size: 11.5px"
              >
                {{ row.subtitle }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="删除时间" width="160">
            <template #default="{ row }">
              <span class="lr-muted lr-num">{{
                formatDateTime(row.deletedAt)
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="清理时间" width="160">
            <template #default="{ row }">
              <span class="lr-muted lr-num">{{
                formatDateTime(row.expireAt)
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="170" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'recycle:restore'"
                link
                type="primary"
                @click="restore(row)"
              >
                恢复
              </el-button>
              <el-button
                v-perms="'recycle:force-delete'"
                link
                type="danger"
                @click="forceDelete(row)"
              >
                彻底删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <p
        v-if="error"
        style="padding: 0 16px 14px; font-size: 12px; color: var(--lr-danger)"
      >
        {{ error }}
      </p>
    </section>
  </LrPage>
</template>
