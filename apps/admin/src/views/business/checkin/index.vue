<script setup lang="ts">
import { computed, reactive, ref } from "vue";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminCheckinTasks,
  getAdminCheckinRecords,
  createAdminCheckinTask,
  deleteAdminCheckinTask
} from "@/api/admin";
import type { CheckinRecordVO, CheckinTaskVO } from "@/api/checkin";
import { useAdminList } from "@/composables/useAdminList";

defineOptions({ name: "CheckinManage" });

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

const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({
  name: "",
  description: "",
  startDate: ""
});

function openCreate() {
  form.name = "";
  form.description = "";
  form.startDate = new Date().toISOString().slice(0, 10);
  dialogVisible.value = true;
}

async function save() {
  if (!form.name.trim()) {
    message("请填写任务名称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const { code, message: msg } = await createAdminCheckinTask(
      accountId.value,
      {
        name: form.name.trim(),
        description: form.description || undefined,
        startDate: form.startDate || undefined
      }
    );
    if (code === 0) {
      message("任务已创建", { type: "success" });
      dialogVisible.value = false;
      tasks.search();
    } else {
      message(userFacingError(msg, "创建失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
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
  <LrPage
    title="打卡管理"
    description="查看账号的打卡任务与历史记录，任务删除会连同记录一并移除。"
    accent="var(--lr-checkin)"
  >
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

      <div v-show="tab === 'task'" class="lr-table-wrap">
        <el-table v-loading="tasks.loading.value" :data="tasks.rows.value">
          <template #empty>
            <LrEmpty
              title="这个账号还没有打卡任务"
              description="新建一个任务后，账号就可以开始每日打卡。"
            />
          </template>
          <el-table-column label="任务名称" min-width="170">
            <template #default="{ row }">
              <span class="lr-strong">{{ row.name }}</span>
            </template>
          </el-table-column>
          <el-table-column label="描述" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="lr-muted">{{ row.description || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="开始日期" width="120">
            <template #default="{ row }">
              <span class="lr-num">{{ formatDate(row.startDate) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="打卡次数" width="105" align="right">
            <template #default="{ row }">
              <span class="lr-num lr-strong">{{ row.totalCount ?? 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="最近打卡" width="150">
            <template #default="{ row }">
              <span class="lr-muted lr-num">{{
                formatDate(row.latestCheckedAt)
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="96" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'checkin:task:delete'"
                link
                type="danger"
                @click="removeTask(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
        <div style="display: flex; justify-content: flex-end; padding: 0 14px">
          <el-pagination
            :current-page="tasks.current.value"
            :page-size="tasks.size.value"
            :total="tasks.total.value"
            layout="total, prev, pager, next"
            background
            @current-change="tasks.pageChange"
          />
        </div>
      </div>

      <div v-show="tab === 'record'" class="lr-table-wrap">
        <el-table v-loading="records.loading.value" :data="records.rows.value">
          <template #empty>
            <LrEmpty
              title="没有打卡记录"
              description="换一个任务名或日期试试。"
            />
          </template>
          <el-table-column label="任务" min-width="170">
            <template #default="{ row }">
              <span class="lr-strong">{{ row.taskName }}</span>
            </template>
          </el-table-column>
          <el-table-column label="打卡日期" width="120">
            <template #default="{ row }">
              <span class="lr-num">{{ formatDate(row.checkinDate) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="200" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="lr-muted">{{ row.remark || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="心情" width="80">
            <template #default="{ row }">{{ row.mood || "—" }}</template>
          </el-table-column>
          <el-table-column label="标签" min-width="150">
            <template #default="{ row }">
              <span class="lr-muted">{{
                (row.tagNames ?? []).join("、") || "—"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="补卡" width="76">
            <template #default="{ row }">
              <span v-if="row.isMend" class="lr-chip">补卡</span>
              <span v-else class="lr-muted">—</span>
            </template>
          </el-table-column>
        </el-table>
        <div style="display: flex; justify-content: flex-end; padding: 0 14px">
          <el-pagination
            :current-page="records.current.value"
            :page-size="records.size.value"
            :total="records.total.value"
            layout="total, prev, pager, next"
            background
            @current-change="records.pageChange"
          />
        </div>
      </div>
    </section>

    <el-dialog v-model="dialogVisible" title="新建打卡任务" width="440px">
      <el-form label-position="top">
        <el-form-item label="任务名称" required>
          <el-input
            v-model="form.name"
            placeholder="例如：早睡早起"
            maxlength="40"
          />
        </el-form-item>
        <el-form-item label="任务描述">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            placeholder="为什么想坚持这件事"
            maxlength="200"
          />
        </el-form-item>
        <el-form-item label="开始日期">
          <el-date-picker
            v-model="form.startDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          创建任务
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>
