<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { ArrowLeft, ArrowRight, Plus } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrIcon from "@/components/lr/LrIcon.vue";
import LrTimeline from "@/components/lr/LrTimeline.vue";
import {
  getCheckinTaskList,
  getCheckinRecordList,
  getCheckinHeatmap,
  checkinTask,
  type CheckinTaskVO,
  type CheckinRecordVO,
  type HeatmapVO
} from "@/api/checkin";

defineOptions({ name: "MeCheckin" });

const router = useRouter();

const loading = ref(false);
const tasks = ref<CheckinTaskVO[]>([]);
const records = ref<CheckinRecordVO[]>([]);
const heatmap = ref<HeatmapVO | null>(null);
const checking = ref<string | number | null>(null);
const today = dayjs().format("YYYY-MM-DD");

/** 日历当前显示月份（可前后切换，最多到本月） */
const cursor = ref(dayjs().startOf("month"));
const isCurrentMonth = computed(() => cursor.value.isSame(dayjs(), "month"));
const monthLabel = computed(() => cursor.value.format("YYYY 年 M 月"));
const WEEK_LABELS = ["一", "二", "三", "四", "五", "六", "日"];

/** 最近记录按打卡日期分组 */
const checkinDate = (item: any) => item.checkinDate as string | undefined;

const checkedTaskIds = computed(() => {
  const ids = new Set<string>();
  records.value
    .filter(item => item.checkinDate === today)
    .forEach(item => ids.add(String(item.taskId)));
  return ids;
});

/** 真日历网格：周一开头补齐空格，逐日标注是否打卡 / 今天 / 未来 */
const calendarCells = computed(() => {
  const start = cursor.value;
  const doneDates = new Set(
    (heatmap.value?.days ?? [])
      .filter(day => day.completedTasks > 0)
      .map(day => day.date)
  );
  const leading = (start.day() + 6) % 7;
  const cells: Array<{
    key: string;
    day: number | null;
    on: boolean;
    today: boolean;
    future: boolean;
  }> = [];
  for (let i = 0; i < leading; i += 1) {
    cells.push({
      key: `blank-${i}`,
      day: null,
      on: false,
      today: false,
      future: false
    });
  }
  for (let day = 1; day <= start.daysInMonth(); day += 1) {
    const date = start.date(day);
    cells.push({
      key: date.format("YYYY-MM-DD"),
      day,
      on: doneDates.has(date.format("YYYY-MM-DD")),
      today: date.format("YYYY-MM-DD") === today,
      future: date.isAfter(dayjs(), "day")
    });
  }
  return cells;
});

async function loadHeatmap() {
  const { code, data } = await getCheckinHeatmap(
    cursor.value.year(),
    cursor.value.month() + 1
  );
  if (code === 0) heatmap.value = data ?? null;
}

/** 切月只重拉日历，不重拉任务与记录 */
function switchMonth(delta: number) {
  const next = cursor.value.add(delta, "month");
  if (next.isAfter(dayjs(), "month")) return;
  cursor.value = next;
  loadHeatmap();
}

async function load() {
  loading.value = true;
  try {
    const [taskRes, recordRes] = await Promise.all([
      getCheckinTaskList({ current: 1, size: 50 }),
      getCheckinRecordList({ current: 1, size: 50 }),
      loadHeatmap()
    ]);
    if (taskRes.code === 0) tasks.value = taskRes.data?.list ?? [];
    if (recordRes.code === 0) records.value = recordRes.data?.list ?? [];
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

// 新建任务走独立页面（/me/checkin/edit），列表只负责跳转
function openCreate() {
  router.push("/me/checkin/edit");
}

function openEdit(task: CheckinTaskVO) {
  router.push({
    path: "/me/checkin/edit",
    query: { id: String(task.id) }
  });
}

onMounted(load);
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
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
              <LrIcon name="ep:calendar" :size="16" />
              打卡日历
            </div>
            <div class="cal-switch">
              <el-button link :icon="ArrowLeft" @click="switchMonth(-1)" />
              <span class="cal-switch-label lr-num">{{ monthLabel }}</span>
              <el-button
                link
                :icon="ArrowRight"
                :disabled="isCurrentMonth"
                @click="switchMonth(1)"
              />
            </div>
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
          <div class="cal-week">
            <span v-for="label in WEEK_LABELS" :key="label">{{ label }}</span>
          </div>
          <div class="cal-grid">
            <span
              v-for="cell in calendarCells"
              :key="cell.key"
              class="cal-cell"
              :class="{
                'is-blank': !cell.day,
                'is-on': cell.on,
                'is-today': cell.today,
                'is-future': cell.future
              }"
            >
              {{ cell.day ?? "" }}
            </span>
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
              <el-button link type="primary" @click="openEdit(task)">
                编辑
              </el-button>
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
        <div class="uc-card-head" style="padding: 20px 22px 0">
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
          style="padding: 24px 8px 28px"
        >
          <div class="uc-empty-title">还没有打卡记录</div>
          <p class="uc-empty-desc">完成第一个任务后，这里会出现记录。</p>
        </div>
        <LrTimeline
          v-else
          :items="records.slice(0, 10)"
          :date-of="checkinDate"
          accent="var(--lr-checkin)"
        >
          <template #item="{ item }">
            <div class="tl-card">
              <div class="tl-head">
                <span class="tl-title">{{ item.taskName }}</span>
                <span v-if="item.isMend" class="uc-pill">补卡</span>
              </div>
              <p v-if="item.remark" class="tl-excerpt">{{ item.remark }}</p>
              <div v-if="item.mood" class="tl-meta">
                <span>{{ item.mood }}</span>
              </div>
            </div>
          </template>
        </LrTimeline>
      </section>
    </div>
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

/* 日历：7 列对齐星期，切月只看月份，不与任务/记录联动 */
.cal-switch {
  display: flex;
  gap: 2px;
  align-items: center;
}

.cal-switch-label {
  min-width: 88px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-2);
  text-align: center;
}

.cal-week {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  margin-top: 18px;
  font-size: 11px;
  color: var(--lr-ink-4);
  text-align: center;
}

.cal-grid {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  gap: 6px;
  margin-top: 8px;
}

.cal-cell {
  display: grid;
  place-items: center;
  aspect-ratio: 1;
  font-size: 11.5px;
  color: var(--lr-ink-2);
  background: var(--lr-surface-soft);
  border-radius: 9px;
}

.cal-cell.is-blank {
  background: transparent;
}

.cal-cell.is-future {
  opacity: 0.45;
}

.cal-cell.is-on {
  font-weight: 650;
  color: #422006;
  background: var(--lr-checkin);
}

.cal-cell.is-today {
  font-weight: 650;
  box-shadow: inset 0 0 0 1.5px var(--lr-checkin);
}

/* 已打卡的今天：用深色描边，否则琥珀色环压在琥珀底色上看不见 */
.cal-cell.is-on.is-today {
  box-shadow: inset 0 0 0 1.5px #422006;
}
</style>
