<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { Plus } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { formatDate, formatMonthDay } from "@/utils/format";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getCheckinTaskList,
  getCheckinRecordList,
  getCheckinHeatmap,
  createCheckinTask,
  checkinTask,
  type CheckinTaskVO,
  type CheckinRecordVO,
  type HeatmapVO
} from "@/api/checkin";

defineOptions({ name: "MeCheckin" });

const loading = ref(false);
const tasks = ref<CheckinTaskVO[]>([]);
const records = ref<CheckinRecordVO[]>([]);
const heatmap = ref<HeatmapVO | null>(null);
const checking = ref<string | number | null>(null);
const today = dayjs().format("YYYY-MM-DD");

const checkedTaskIds = computed(() => {
  const ids = new Set<string>();
  records.value
    .filter(item => item.checkinDate === today)
    .forEach(item => ids.add(String(item.taskId)));
  return ids;
});

const heatCells = computed(() => {
  const days = heatmap.value?.days ?? [];
  return days.map(item => ({
    date: item.date,
    on: item.completedTasks > 0,
    today: item.date === today
  }));
});

async function load() {
  loading.value = true;
  const now = dayjs();
  try {
    const [taskRes, recordRes, heatRes] = await Promise.all([
      getCheckinTaskList({ current: 1, size: 50 }),
      getCheckinRecordList({ current: 1, size: 50 }),
      getCheckinHeatmap(now.year(), now.month() + 1)
    ]);
    if (taskRes.code === 0) tasks.value = taskRes.data?.list ?? [];
    if (recordRes.code === 0) records.value = recordRes.data?.list ?? [];
    if (heatRes.code === 0) heatmap.value = heatRes.data;
  } finally {
    loading.value = false;
  }
}

async function doCheckin(task: CheckinTaskVO) {
  checking.value = task.id;
  try {
    const { code, message: msg } = await checkinTask(task.id, {
      checkinDate: today
    });
    if (code === 0) {
      message(`「${task.name}」打卡成功`, { type: "success" });
      await load();
    } else {
      message(userFacingError(msg, "打卡失败，请稍后重试"), { type: "error" });
    }
  } finally {
    checking.value = null;
  }
}

const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({
  name: "",
  description: "",
  startDate: today
});

function openCreate() {
  form.name = "";
  form.description = "";
  form.startDate = today;
  dialogVisible.value = true;
}

async function save() {
  if (!form.name.trim()) {
    message("请填写任务名称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const { code, message: msg } = await createCheckinTask({
      name: form.name.trim(),
      description: form.description || undefined,
      startDate: form.startDate || undefined
    });
    if (code === 0) {
      message("任务已创建", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(msg, "创建失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

onMounted(load);
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">打卡</h1>
        <p class="uc-subtitle">每天一点点，连续性会替你说话。</p>
      </div>
      <el-button type="primary" round :icon="Plus" @click="openCreate">
        新建任务
      </el-button>
    </div>

    <div v-loading="loading" class="uc-grid">
      <section class="uc-card uc-span-5">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:data-line" :size="16" />
              本月节奏
            </div>
            <span class="uc-pill">{{ dayjs().format("M 月") }}</span>
          </div>
          <div class="checkin-streak">
            <div>
              <div class="uc-list-meta">连续</div>
              <div class="checkin-streak-value lr-num">
                {{ heatmap?.currentStreak ?? 0 }}<span> 天</span>
              </div>
            </div>
            <div>
              <div class="uc-list-meta">最佳</div>
              <div class="checkin-streak-value lr-num">
                {{ heatmap?.bestStreak ?? 0 }}<span> 天</span>
              </div>
            </div>
            <div>
              <div class="uc-list-meta">本月打卡</div>
              <div class="checkin-streak-value lr-num">
                {{ heatmap?.monthCheckinDays ?? 0 }}<span> 天</span>
              </div>
            </div>
          </div>
          <div class="uc-heat" style="margin-top: 20px">
            <div
              v-for="cell in heatCells"
              :key="cell.date"
              class="uc-heat-cell"
              :class="{ 'is-on': cell.on, 'is-today': cell.today }"
              :title="cell.date"
            />
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-7">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:checked" :size="16" />
              我的任务
            </div>
            <span class="uc-pill">{{ dayjs().format("M 月 D 日") }}</span>
          </div>

          <div
            v-if="tasks.length === 0"
            class="uc-empty"
            style="padding: 30px 8px"
          >
            <div class="uc-empty-title">还没有打卡任务</div>
            <p class="uc-empty-desc">挑一件想坚持的事，建个任务吧。</p>
            <el-button type="primary" round @click="openCreate"
              >新建任务</el-button
            >
          </div>

          <div v-else class="uc-list">
            <div v-for="task in tasks" :key="task.id" class="uc-list-row">
              <div
                class="uc-icon-tile"
                style="--tile-color: #d97706; --tile-bg: #fff3e0"
              >
                {{ (task.name || "?").slice(0, 1) }}
              </div>
              <div style="flex: 1; min-width: 0">
                <div class="uc-list-title">{{ task.name }}</div>
                <div class="uc-list-meta">
                  已打卡 {{ task.totalCount ?? 0 }} 次
                  <template v-if="task.description">
                    · {{ task.description }}</template
                  >
                </div>
              </div>
              <el-button
                v-if="checkedTaskIds.has(String(task.id))"
                round
                disabled
              >
                今日已打卡
              </el-button>
              <el-button
                v-else
                type="primary"
                round
                :loading="checking === task.id"
                @click="doCheckin(task)"
              >
                打卡
              </el-button>
            </div>
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-12">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:clock" :size="16" />
              最近记录
            </div>
            <span class="lr-muted" style="font-size: 12px">
              共 {{ records.length }} 条
            </span>
          </div>
          <div
            v-if="records.length === 0"
            class="uc-empty"
            style="padding: 24px 8px"
          >
            <div class="uc-empty-title">还没有打卡记录</div>
            <p class="uc-empty-desc">完成第一个任务后，这里会出现记录。</p>
          </div>
          <div v-else class="uc-list">
            <div
              v-for="record in records.slice(0, 10)"
              :key="record.id"
              class="uc-list-row"
            >
              <div class="uc-list-meta lr-num" style="width: 56px">
                {{ formatMonthDay(record.checkinDate) }}
              </div>
              <div style="flex: 1">
                <div class="uc-list-title">{{ record.taskName }}</div>
                <div class="uc-list-meta">{{ record.remark || "—" }}</div>
              </div>
              <span v-if="record.isMend" class="uc-pill">补卡</span>
              <span class="uc-pill">{{ record.mood || "✓" }}</span>
            </div>
          </div>
        </div>
      </section>
    </div>

    <el-dialog v-model="dialogVisible" title="新建打卡任务" width="420px">
      <el-form label-position="top">
        <el-form-item label="任务名称" required>
          <el-input
            v-model="form.name"
            maxlength="40"
            placeholder="例如：每天读 20 分钟书"
          />
        </el-form-item>
        <el-form-item label="说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            maxlength="120"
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
        <el-button type="primary" :loading="saving" @click="save"
          >创建任务</el-button
        >
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.checkin-streak {
  display: flex;
  gap: 34px;
}

.checkin-streak-value {
  margin-top: 4px;
  font-size: 26px;
  font-weight: 650;
  letter-spacing: -0.02em;
}

.checkin-streak-value span {
  font-size: 12px;
  font-weight: 500;
  color: var(--lr-ink-3);
}
</style>
