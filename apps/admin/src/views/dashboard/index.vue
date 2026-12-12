<script setup lang="ts">
import { userFacingError } from "@/utils/errors";
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import dayjs from "dayjs";
import { Refresh } from "@element-plus/icons-vue";
import { getDashboardStats, type DashboardStatsVO } from "@/api/dashboard";
import LrPage from "@/components/lr/LrPage.vue";
import LrIcon from "@/components/lr/LrIcon.vue";
import LrChart from "@/components/lr/LrChart.vue";
import { MODULE_COLORS } from "@/utils/moduleColor";
import { useTheme } from "@/composables/useTheme";
import type { EChartsOption } from "echarts";

defineOptions({ name: "Dashboard" });

const router = useRouter();
const loading = ref(true);
const error = ref("");

const stats = ref<DashboardStatsVO>({
  userCount: 0,
  diaryCount: 0,
  checkinCount: 0,
  ledgerCount: 0,
  memorialCount: 0,
  knowledgeCount: 0,
  todayDiaryCount: 0,
  todayCheckinCount: 0,
  todayLedgerCount: 0,
  dailyActivity: []
});

const todayText = computed(() => {
  const now = dayjs();
  const weekday = ["日", "一", "二", "三", "四", "五", "六"][now.day()];
  return `${now.format("M 月 D 日")} · 周${weekday}`;
});

const todayTotal = computed(
  () =>
    stats.value.todayDiaryCount +
    stats.value.todayCheckinCount +
    stats.value.todayLedgerCount
);

const activity = computed(() => stats.value.dailyActivity ?? []);

const ledgerRows = computed(() => [
  {
    key: "diary",
    label: "日记",
    value: stats.value.diaryCount,
    path: "/diary/list",
    icon: "ep:notebook",
    hint: "文字与图片记录"
  },
  {
    key: "ledger",
    label: "记账",
    value: stats.value.ledgerCount,
    path: "/ledger/list",
    icon: "ep:wallet",
    hint: "流水与账本"
  },
  {
    key: "checkin",
    label: "打卡",
    value: stats.value.checkinCount,
    path: "/checkin/list",
    icon: "ep:checked",
    hint: "习惯与连续天数"
  },
  {
    key: "memorial",
    label: "纪念日",
    value: stats.value.memorialCount,
    path: "/memorial/list",
    icon: "ep:calendar",
    hint: "值得记住的日子"
  },
  {
    key: "knowledge",
    label: "知识库",
    value: stats.value.knowledgeCount,
    path: "/knowledge/list",
    icon: "ep:collection",
    hint: "文档与问答"
  }
]);

async function load() {
  loading.value = true;
  error.value = "";
  try {
    const { code, data, message } = await getDashboardStats();
    if (code === 0 && data) {
      stats.value = data;
    } else {
      error.value = message || "统计加载失败";
    }
  } catch (e: any) {
    error.value = userFacingError(e?.message, "统计加载失败，请稍后重试");
  } finally {
    loading.value = false;
  }
}

// ── 图表：面积趋势 + 环形占比（配色读 token，主题切换重绘）──
const { isDark } = useTheme();

/** 从 CSS 变量读当前主色，图表跟随主题。 */
function readVar(name: string, fallback: string): string {
  const v = getComputedStyle(document.documentElement).getPropertyValue(name).trim();
  return v || fallback;
}

const themeKey = computed(() => (isDark.value ? "dark" : "light") + readVar("--lr-primary", ""));

const moduleList = computed(() => [
  { key: "diary", label: "日记", value: stats.value.diaryCount },
  { key: "checkin", label: "打卡", value: stats.value.checkinCount },
  { key: "memorial", label: "纪念日", value: stats.value.memorialCount },
  { key: "knowledge", label: "知识库", value: stats.value.knowledgeCount }
]);

const inkSoft = computed(() => readVar("--lr-ink-3", "#8f867a"));
const lineColor = computed(() => readVar("--lr-line", "#ece3d9"));

const trendOption = computed<EChartsOption>(() => {
  const dates = activity.value.map(item => dayjs(item.date).format("M/D"));
  const diaryData = activity.value.map(item => item.diaryCount);
  const checkinData = activity.value.map(item => item.checkinCount);
  const area = (color: string) => ({
    color: {
      type: "linear" as const,
      x: 0,
      y: 0,
      x2: 0,
      y2: 1,
      colorStops: [
        { offset: 0, color: `${color}55` },
        { offset: 1, color: `${color}00` }
      ]
    }
  });
  return {
    grid: { left: 8, right: 12, top: 30, bottom: 8, containLabel: true },
    legend: { top: 0, right: 0, icon: "roundRect", itemWidth: 10, itemHeight: 10, textStyle: { color: inkSoft.value } },
    tooltip: { trigger: "axis" },
    xAxis: {
      type: "category",
      boundaryGap: false,
      data: dates,
      axisLine: { lineStyle: { color: lineColor.value } },
      axisTick: { show: false },
      axisLabel: { color: inkSoft.value, fontSize: 11 }
    },
    yAxis: {
      type: "value",
      minInterval: 1,
      splitLine: { lineStyle: { color: lineColor.value, type: "dashed" } },
      axisLabel: { color: inkSoft.value, fontSize: 11 }
    },
    series: [
      {
        name: "日记",
        type: "line",
        smooth: true,
        showSymbol: false,
        data: diaryData,
        lineStyle: { width: 2, color: MODULE_COLORS.diary },
        itemStyle: { color: MODULE_COLORS.diary },
        areaStyle: area(MODULE_COLORS.diary)
      },
      {
        name: "打卡",
        type: "line",
        smooth: true,
        showSymbol: false,
        data: checkinData,
        lineStyle: { width: 2, color: MODULE_COLORS.checkin },
        itemStyle: { color: MODULE_COLORS.checkin },
        areaStyle: area(MODULE_COLORS.checkin)
      }
    ]
  };
});

const shareOption = computed<EChartsOption>(() => ({
  tooltip: { trigger: "item", formatter: "{b}：{c}（{d}%）" },
  legend: {
    bottom: 0,
    icon: "roundRect",
    itemWidth: 10,
    itemHeight: 10,
    textStyle: { color: inkSoft.value }
  },
  series: [
    {
      type: "pie",
      radius: ["52%", "74%"],
      center: ["50%", "44%"],
      avoidLabelOverlap: true,
      itemStyle: { borderWidth: 2, borderColor: readVar("--lr-surface", "#fff"), borderRadius: 6 },
      label: { show: false },
      emphasis: { label: { show: true, fontSize: 14, fontWeight: 600 } },
      data: moduleList.value.map(m => ({
        name: m.label,
        value: m.value,
        itemStyle: { color: MODULE_COLORS[m.key] }
      }))
    }
  ]
}));

onMounted(load);
</script>

<template>
  <LrPage
    title="记录总览"
    :description="`${todayText} · 今天新增 ${todayTotal} 条记录`"
  >
    <template #actions>
      <el-button :icon="Refresh" :loading="loading" @click="load">
        刷新
      </el-button>
    </template>

    <div v-loading="loading" class="dash">
      <section class="lr-surface dash-hero">
        <div class="dash-today">
          <div class="dash-today-head">
            <div>
              <div class="dash-today-title">今天</div>
              <div class="dash-today-sub">
                日记 {{ stats.todayDiaryCount }} · 打卡
                {{ stats.todayCheckinCount }} · 记账
                {{ stats.todayLedgerCount }}
              </div>
            </div>
            <div class="dash-tickers">
              <div class="dash-ticker">
                <span class="lr-dot" :style="{ '--dot-color': MODULE_COLORS.diary }" />
                <span class="lr-muted">日记</span>
                <b class="lr-num">{{ stats.diaryCount }}</b>
              </div>
              <div class="dash-ticker">
                <span class="lr-dot" :style="{ '--dot-color': MODULE_COLORS.home }" />
                <span class="lr-muted">记账</span>
                <b class="lr-num">{{ stats.ledgerCount }}</b>
              </div>
              <div class="dash-ticker">
                <span class="lr-dot" :style="{ '--dot-color': MODULE_COLORS.checkin }" />
                <span class="lr-muted">打卡</span>
                <b class="lr-num">{{ stats.checkinCount }}</b>
              </div>
            </div>
          </div>

          <p v-if="error" class="dash-error">{{ error }}</p>
        </div>

        <div class="dash-ledger">
          <div class="dash-ledger-head">
            <span class="lr-strong">总账</span>
            <span class="lr-muted" style="font-size: 11.5px">
              账号 {{ stats.userCount }} 个
            </span>
          </div>
          <div
            v-for="row in ledgerRows"
            :key="row.key"
            class="dash-ledger-row"
            @click="router.push(row.path)"
          >
            <span
              class="dash-ledger-icon"
              :style="{
                color: MODULE_COLORS[row.key],
                background: `${MODULE_COLORS[row.key]}14`
              }"
            >
              <LrIcon :name="row.icon" :size="16" />
            </span>
            <span class="dash-ledger-main">
              <span class="dash-ledger-label">{{ row.label }}</span>
              <span class="dash-ledger-hint">{{ row.hint }}</span>
            </span>
            <span class="dash-ledger-value lr-num">{{ row.value }}</span>
          </div>
        </div>
      </section>

      <section class="dash-charts">
        <div class="lr-surface dash-card">
          <div class="dash-card-head">
            <span class="lr-strong">近 14 天活动趋势</span>
            <span class="lr-muted" style="font-size: 11.5px">日记 / 打卡</span>
          </div>
          <LrChart :option="trendOption" :theme-key="themeKey" height="260px" />
        </div>

        <div class="lr-surface dash-card">
          <div class="dash-card-head">
            <span class="lr-strong">模块内容占比</span>
            <span class="lr-muted" style="font-size: 11.5px">全站</span>
          </div>
          <LrChart :option="shareOption" :theme-key="themeKey" height="260px" />
        </div>
      </section>

      <section class="dash-bottom">
        <div class="lr-surface dash-card">
          <div class="dash-card-head">
            <span class="lr-strong">快捷入口</span>
          </div>
          <div class="dash-links">
            <router-link to="/diary/list" class="dash-link">
              <LrIcon name="ep:notebook" :size="16" />
              日记列表
            </router-link>
            <router-link to="/ledger/list" class="dash-link">
              <LrIcon name="ep:wallet" :size="16" />
              记账流水
            </router-link>
            <router-link to="/ops/recycle" class="dash-link">
              <LrIcon name="ep:delete" :size="16" />
              回收站
            </router-link>
            <router-link to="/ops/reminder" class="dash-link">
              <LrIcon name="ep:bell" :size="16" />
              提醒与通知
            </router-link>
          </div>
        </div>

        <div class="lr-surface dash-card">
          <div class="dash-card-head">
            <span class="lr-strong">口径说明</span>
          </div>
          <p class="dash-note">
            总账统计全站数据，日记与记账已排除回收站中的内容；今日计数按记录日期统计。
            活动缎带每条柱子依次代表日记、打卡、记账的当日新增量。
          </p>
        </div>
      </section>
    </div>
  </LrPage>
</template>

<style scoped lang="scss">
.dash {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.dash-hero {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(300px, 1fr);
  overflow: hidden;
}

.dash-today {
  padding: 22px 24px 18px;
  border-right: 1px solid var(--lr-line);
}

.dash-today-head {
  display: flex;
  gap: 18px;
  align-items: flex-start;
  justify-content: space-between;
}

.dash-today-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink-3);
}

.dash-today-sub {
  margin-top: 4px;
  font-size: 20px;
  font-weight: 650;
  color: var(--lr-ink);
  letter-spacing: -0.01em;
}

.dash-tickers {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 118px;
}

.dash-ticker {
  display: flex;
  gap: 7px;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
}

.dash-ticker b {
  font-weight: 600;
}

.dash-error {
  margin: 10px 0 0;
  font-size: 12px;
  color: var(--lr-danger);
}

.dash-ledger {
  padding: 18px 20px;
}

.dash-ledger-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 0 4px 10px;
  font-size: 13px;
}

.dash-ledger-row {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 10px 6px;
  cursor: pointer;
  border-top: 1px solid var(--lr-line);
  border-radius: 8px;
  transition: background 140ms ease;
}

.dash-ledger-row:hover {
  background: var(--lr-surface-2);
}

.dash-ledger-icon {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
}

.dash-ledger-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
}

.dash-ledger-label {
  font-size: 13.5px;
  font-weight: 550;
  color: var(--lr-ink);
}

.dash-ledger-hint {
  margin-top: 2px;
  font-size: 11px;
  color: var(--lr-ink-3);
}

.dash-ledger-value {
  font-size: 20px;
  font-weight: 650;
  color: var(--lr-ink);
  letter-spacing: -0.02em;
}

.dash-charts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.dash-bottom {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.dash-card {
  padding: 18px 20px;
}

.dash-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 13px;
}

.dash-links {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.dash-link {
  display: flex;
  gap: 7px;
  align-items: center;
  height: 34px;
  padding: 0 12px;
  font-size: 12.5px;
  color: var(--lr-ink-2);
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 9px;
  transition:
    border-color 140ms ease,
    color 140ms ease;
}

.dash-link:hover {
  color: var(--lr-primary);
  border-color: var(--lr-primary-soft);
}

.dash-note {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.8;
  color: var(--lr-ink-3);
}

@media (width <= 1100px) {
  .dash-hero {
    grid-template-columns: 1fr;
  }

  .dash-today {
    border-right: 0;
    border-bottom: 1px solid var(--lr-line);
  }

  .dash-bottom {
    grid-template-columns: 1fr;
  }

  .dash-charts {
    grid-template-columns: 1fr;
  }
}
</style>
