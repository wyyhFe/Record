<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import dayjs from "dayjs";
import { useUserStoreHook } from "@/store/modules/user";
import { getDiaryList, type DiaryVO } from "@/api/diary";
import { getLedgerEntryList, type LedgerEntryVO } from "@/api/ledger";
import {
  getCheckinHeatmap,
  getCheckinRecordList,
  type HeatmapVO,
  type CheckinRecordVO
} from "@/api/checkin";
import { getMemorialList, type MemorialVO } from "@/api/memorial";
import {
  daysUntil,
  formatDate,
  formatMoney,
  formatMonthDay
} from "@/utils/format";
import LrIcon from "@/components/lr/LrIcon.vue";

defineOptions({ name: "MeHome" });

const router = useRouter();
const userStore = useUserStoreHook();
const loading = ref(true);

const recentDiaries = ref<DiaryVO[]>([]);
const monthEntries = ref<LedgerEntryVO[]>([]);
const heatmap = ref<HeatmapVO | null>(null);
const recentRecords = ref<CheckinRecordVO[]>([]);
const memorials = ref<MemorialVO[]>([]);

const greeting = computed(() => {
  const hour = dayjs().hour();
  if (hour < 6) return "夜深了";
  if (hour < 11) return "早上好";
  if (hour < 14) return "中午好";
  if (hour < 18) return "下午好";
  return "晚上好";
});

const todayText = computed(() => {
  const now = dayjs();
  const weekday = ["日", "一", "二", "三", "四", "五", "六"][now.day()];
  return `${now.format("YYYY 年 M 月 D 日")} · 周${weekday}`;
});

const income = computed(() =>
  monthEntries.value
    .filter(item => Number(item.type) === 1)
    .reduce((sum, item) => sum + Number(item.amount || 0), 0)
);
const expense = computed(() =>
  monthEntries.value
    .filter(item => Number(item.type) === 2)
    .reduce((sum, item) => sum + Number(item.amount || 0), 0)
);
const balance = computed(() => income.value - expense.value);

const monthDiaryCount = computed(() => {
  const month = dayjs().format("YYYY-MM");
  return recentDiaries.value.filter(item =>
    (item.recordDate || "").startsWith(month)
  ).length;
});

const upcomingMemorials = computed(() =>
  memorials.value
    .map(item => ({
      ...item,
      next: item.annualRepeat
        ? nextOccurrenceOf(item.memorialDate)
        : item.memorialDate
    }))
    .filter(item => item.next)
    .sort((a, b) => (a.next! < b.next! ? -1 : 1))
    .slice(0, 3)
);

function nextOccurrenceOf(date: string) {
  const original = dayjs(date);
  const now = dayjs().startOf("day");
  let next = original.year(now.year());
  if (next.isBefore(now, "day")) next = next.add(1, "year");
  return next.format("YYYY-MM-DD");
}

const heatCells = computed(() => {
  const days = heatmap.value?.days ?? [];
  const today = dayjs().format("YYYY-MM-DD");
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
    const [diaryRes, ledgerRes, heatRes, recordRes, memorialRes] =
      await Promise.allSettled([
        getDiaryList({ current: 1, size: 100 }),
        getLedgerEntryList({
          current: 1,
          size: 100,
          year: now.year(),
          month: now.month() + 1
        }),
        getCheckinHeatmap(now.year(), now.month() + 1),
        getCheckinRecordList({ current: 1, size: 5 }),
        getMemorialList({ current: 1, size: 50 })
      ]);
    if (diaryRes.status === "fulfilled" && diaryRes.value.code === 0) {
      recentDiaries.value = (diaryRes.value.data?.list ?? []).slice(0, 5);
    }
    if (ledgerRes.status === "fulfilled" && ledgerRes.value.code === 0) {
      monthEntries.value = ledgerRes.value.data?.list ?? [];
    }
    if (heatRes.status === "fulfilled" && heatRes.value.code === 0) {
      heatmap.value = heatRes.value.data;
    }
    if (recordRes.status === "fulfilled" && recordRes.value.code === 0) {
      recentRecords.value = recordRes.value.data?.list ?? [];
    }
    if (memorialRes.status === "fulfilled" && memorialRes.value.code === 0) {
      memorials.value = memorialRes.value.data?.list ?? [];
    }
  } finally {
    loading.value = false;
  }
}

onMounted(load);
</script>

<template>
  <div class="uc-page">
    <section class="uc-hero">
      <div class="uc-hero-title">
        {{ greeting }}，{{ userStore.nickname || "记录者" }}
      </div>
      <div class="uc-hero-sub">{{ todayText }} · 今天也值得被记录。</div>

      <div class="uc-hero-metrics">
        <div>
          <div class="uc-hero-metric-label">本月结余</div>
          <div class="uc-hero-metric-value lr-num">
            ¥{{ formatMoney(balance) }}
          </div>
        </div>
        <div>
          <div class="uc-hero-metric-label">连续打卡</div>
          <div class="uc-hero-metric-value lr-num">
            {{ heatmap?.currentStreak ?? 0
            }}<span style="font-size: 14px; font-weight: 500"> 天</span>
          </div>
        </div>
        <div>
          <div class="uc-hero-metric-label">本月日记</div>
          <div class="uc-hero-metric-value lr-num">
            {{ monthDiaryCount
            }}<span style="font-size: 14px; font-weight: 500"> 篇</span>
          </div>
        </div>
      </div>

      <div
        style="
          display: flex;
          flex-wrap: wrap;
          gap: 10px;
          margin-top: 26px;
          position: relative;
          z-index: 1;
        "
      >
        <el-button round @click="router.push('/me/diary')">写日记</el-button>
        <el-button round @click="router.push('/me/ledger')">记一笔</el-button>
        <el-button round @click="router.push('/me/checkin')">去打卡</el-button>
      </div>
    </section>

    <div v-loading="loading" class="uc-grid" style="margin-top: 18px">
      <section class="uc-card uc-span-7">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:notebook" :size="16" />
              最近日记
            </div>
            <el-button link type="primary" @click="router.push('/me/diary')">
              全部日记
            </el-button>
          </div>

          <div v-if="recentDiaries.length === 0" class="uc-empty">
            <div class="uc-empty-title">还没有日记</div>
            <p class="uc-empty-desc">今天发生的一件小事，也值得写下来。</p>
            <el-button type="primary" round @click="router.push('/me/diary')">
              写第一篇
            </el-button>
          </div>

          <div v-else class="uc-list">
            <div
              v-for="item in recentDiaries"
              :key="item.id"
              class="uc-list-row"
              style="cursor: pointer"
              @click="router.push('/me/diary')"
            >
              <div class="uc-list-date lr-num">
                {{ formatMonthDay(item.recordDate) }}
              </div>
              <div style="flex: 1; min-width: 0">
                <div class="uc-list-title">{{ item.title }}</div>
                <div class="uc-list-meta">{{ item.content }}</div>
              </div>
              <span class="uc-pill">{{ item.mood || "—" }}</span>
            </div>
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-5">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:wallet" :size="16" />
              本月账本
            </div>
            <el-button link type="primary" @click="router.push('/me/ledger')">
              去记账
            </el-button>
          </div>
          <div class="home-money">
            <div>
              <div class="uc-list-meta">支出</div>
              <div
                class="home-money-value lr-num"
                style="color: var(--lr-danger)"
              >
                ¥{{ formatMoney(expense) }}
              </div>
            </div>
            <div>
              <div class="uc-list-meta">收入</div>
              <div
                class="home-money-value lr-num"
                style="color: var(--lr-success)"
              >
                ¥{{ formatMoney(income) }}
              </div>
            </div>
          </div>
          <div class="home-heat">
            <div
              v-for="cell in heatCells"
              :key="cell.date"
              class="uc-heat-cell"
              :class="{ 'is-on': cell.on, 'is-today': cell.today }"
              :title="cell.date"
            />
          </div>
          <div class="uc-list-meta" style="margin-top: 8px">
            本月打卡 {{ heatmap?.monthCheckinDays ?? 0 }} 天 · 最佳连续
            {{ heatmap?.bestStreak ?? 0 }} 天
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-6">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:calendar" :size="16" />
              即将到来
            </div>
            <el-button link type="primary" @click="router.push('/me/memorial')">
              全部纪念日
            </el-button>
          </div>
          <div
            v-if="upcomingMemorials.length === 0"
            class="uc-empty"
            style="padding: 24px 8px"
          >
            <div class="uc-empty-title">还没有纪念日</div>
            <p class="uc-empty-desc">把重要的日子记下来。</p>
          </div>
          <div v-else class="uc-list">
            <div
              v-for="item in upcomingMemorials"
              :key="item.id"
              class="uc-list-row"
            >
              <div
                class="uc-icon-tile"
                style="--tile-color: var(--lr-memorial); --tile-bg: color-mix(in srgb, var(--lr-memorial) 12%, transparent)"
              >
                {{ item.title.slice(0, 1) }}
              </div>
              <div style="flex: 1">
                <div class="uc-list-title">{{ item.title }}</div>
                <div class="uc-list-meta">{{ formatDate(item.next) }}</div>
              </div>
              <span
                class="uc-pill"
                style="--pill-color: var(--lr-memorial); --pill-bg: color-mix(in srgb, var(--lr-memorial) 10%, transparent)"
              >
                {{
                  daysUntil(item.next) === 0
                    ? "就是今天"
                    : `${daysUntil(item.next)} 天后`
                }}
              </span>
            </div>
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-6">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:checked" :size="16" />
              最近打卡
            </div>
            <el-button link type="primary" @click="router.push('/me/checkin')">
              去打卡
            </el-button>
          </div>
          <div
            v-if="recentRecords.length === 0"
            class="uc-empty"
            style="padding: 24px 8px"
          >
            <div class="uc-empty-title">还没有打卡记录</div>
            <p class="uc-empty-desc">创建一个任务，从今天开始。</p>
          </div>
          <div v-else class="uc-list">
            <div
              v-for="item in recentRecords"
              :key="item.id"
              class="uc-list-row"
            >
              <div
                class="uc-icon-tile"
                style="--tile-color: var(--lr-checkin); --tile-bg: color-mix(in srgb, var(--lr-checkin) 14%, transparent)"
              >
                {{ item.mood || "✓" }}
              </div>
              <div style="flex: 1">
                <div class="uc-list-title">{{ item.taskName }}</div>
                <div class="uc-list-meta">
                  {{ formatDate(item.checkinDate) }}
                </div>
              </div>
              <span v-if="item.isMend" class="uc-pill">补卡</span>
            </div>
          </div>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped lang="scss">
.uc-list-date {
  flex: 0 0 auto;
  width: 46px;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

.home-money {
  display: flex;
  gap: 34px;
}

.home-money-value {
  margin-top: 4px;
  font-size: 24px;
  font-weight: 650;
  letter-spacing: -0.02em;
}

.home-heat {
  display: grid;
  grid-template-columns: repeat(15, minmax(0, 1fr));
  gap: 6px;
  margin-top: 20px;
}
</style>
