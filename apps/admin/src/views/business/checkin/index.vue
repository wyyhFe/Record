<script setup lang="ts">
import { computed, ref } from "vue";
import { useRouter } from "vue-router";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrTimeline from "@/components/lr/LrTimeline.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminCheckinTasks,
  getAdminCheckinRecords,
  deleteAdminCheckinTask
} from "@/api/admin";
import type { CheckinRecordVO, CheckinTaskVO } from "@/api/checkin";
import { useAdminList } from "@/composables/useAdminList";

defineOptions({ name: "CheckinManage" });

const router = useRouter();

const tab = ref<"task" | "record">("task");

const tasks = useAdminList<CheckinTaskVO>(getAdminCheckinTasks, { name: "" });
const records = useAdminList<CheckinRecordVO>(getAdminCheckinRecords, {
  taskName: "",
  checkinDate: ""
});

const accountId = computed({
  get: () => tasks.accountId.value,
  set: (value: string) => {
    tasks.accountId.value = value;
    records.accountId.value = value;
  }
});

// 两个时间线共用一个组件，日期口径不同：任务按开始日期，记录按打卡日期
const taskDate = (item: any) => item.startDate as string | undefined;
const recordDate = (item: any) => item.checkinDate as string | undefined;

// 新建 / 编辑都走独立页面（/checkin/edit），管理台列表只负责跳转
function openCreate() {
  if (!accountId.value) {
    message("请先选择账号", { type: "warning" });
    return;
  }
  router.push({ path: "/checkin/edit", query: { accountId: accountId.value } });
}

function openEdit(row: any) {
  if (!accountId.value) return;
  router.push({
    path: "/checkin/edit",
    query: { accountId: accountId.value, id: String(row.id) }
  });
}

async function removeTask(row: any) {
  const ok = await confirmAction(
    `删除任务《${row.name}》会同时删除其打卡记录。`,
    "删除打卡任务",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteAdminCheckinTask(
    accountId.value,
    row.id
  );
  if (code === 0) {
    message("任务已删除", { type: "success" });
    tasks.load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}
</script>

<template>
  <LrPage title="打卡管理" accent="var(--lr-checkin)">
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <el-radio-group v-model="tab">
          <el-radio-button value="task">打卡任务</el-radio-button>
          <el-radio-button value="record">打卡记录</el-radio-button>
        </el-radio-group>

        <template v-if="tab === 'task'">
          <el-input
            v-model="tasks.filters.name"
            placeholder="搜索任务名称"
            clearable
            style="width: 190px"
            @keyup.enter="tasks.search"
          />
          <el-button type="primary" :icon="Search" @click="tasks.search">
            查询
          </el-button>
          <el-button :icon="Refresh" @click="tasks.reset">重置</el-button>
          <span class="lr-toolbar-spacer" />
          <el-button
            v-perms="'checkin:task:create'"
            type="primary"
            :icon="Plus"
            @click="openCreate"
          >
            新建任务
          </el-button>
        </template>

        <template v-else>
          <el-input
            v-model="records.filters.taskName"
            placeholder="搜索任务名称"
            clearable
            style="width: 170px"
            @keyup.enter="records.search"
          />
          <el-date-picker
            v-model="records.filters.checkinDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="打卡日期"
            style="width: 150px"
          />
          <el-button type="primary" :icon="Search" @click="records.search">
            查询
          </el-button>
          <el-button :icon="Refresh" @click="records.reset">重置</el-button>
          <span class="lr-toolbar-spacer" />
        </template>
      </div>

      <LrTimeline
        v-show="tab === 'task'"
        :items="tasks.rows.value"
        :loading="tasks.loading.value"
        :date-of="taskDate"
        accent="var(--lr-checkin)"
        empty-title="这个账号还没有打卡任务"
        empty-description="新建一个任务后，账号就可以开始每日打卡。"
      >
        <template #item="{ item }">
          <div class="tl-card">
            <div class="tl-head">
              <span class="tl-title">{{ item.name }}</span>
              <span class="lr-chip">已打卡 {{ item.totalCount ?? 0 }} 次</span>
            </div>
            <p v-if="item.description" class="tl-excerpt">
              {{ item.description }}
            </p>
            <div class="tl-meta">
              <span>开始 {{ formatDate(item.startDate) }}</span>
              <span>最近打卡 {{ formatDate(item.latestCheckedAt) }}</span>
            </div>
            <div class="tl-actions">
              <el-button link type="primary" @click="openEdit(item)">
                编辑
              </el-button>
              <el-button
                v-perms="'checkin:task:delete'"
                link
                type="danger"
                @click="removeTask(item)"
              >
                删除
              </el-button>
            </div>
          </div>
        </template>

        <template #footer>
          <el-pagination
            :current-page="tasks.current.value"
            :page-size="tasks.size.value"
            :total="tasks.total.value"
            layout="total, prev, pager, next"
            background
            @current-change="tasks.pageChange"
          />
        </template>
      </LrTimeline>

      <LrTimeline
        v-show="tab === 'record'"
        :items="records.rows.value"
        :loading="records.loading.value"
        :date-of="recordDate"
        accent="var(--lr-checkin)"
        empty-title="没有打卡记录"
        empty-description="换一个任务名或日期试试。"
      >
        <template #item="{ item }">
          <div class="tl-card">
            <div class="tl-head">
              <span class="tl-title">{{ item.taskName }}</span>
              <span v-if="item.isMend" class="lr-chip">补卡</span>
            </div>
            <p v-if="item.remark" class="tl-excerpt">{{ item.remark }}</p>
            <div
              v-if="item.mood || (item.tagNames && item.tagNames.length > 0)"
              class="tl-meta"
            >
              <span v-if="item.mood">心情 {{ item.mood }}</span>
              <span v-if="item.tagNames && item.tagNames.length">
                标签 {{ item.tagNames.join("、") }}
              </span>
            </div>
          </div>
        </template>

        <template #footer>
          <el-pagination
            :current-page="records.current.value"
            :page-size="records.size.value"
            :total="records.total.value"
            layout="total, prev, pager, next"
            background
            @current-change="records.pageChange"
          />
        </template>
      </LrTimeline>
    </section>
  </LrPage>
</template>
