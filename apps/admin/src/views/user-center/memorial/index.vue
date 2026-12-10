<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { Plus } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, daysUntil } from "@/utils/format";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getMemorialList,
  createMemorial,
  updateMemorial,
  deleteMemorial,
  type MemorialVO
} from "@/api/memorial";

defineOptions({ name: "MeMemorial" });

const router = useRouter();

const loading = ref(false);
const rows = ref<MemorialVO[]>([]);

const TYPE_LABELS: Record<string, string> = {
  BIRTHDAY: "生日",
  ANNIVERSARY: "纪念日",
  HOLIDAY: "节日",
  OTHER: "其他"
};

function nextDate(row: MemorialVO) {
  if (!row.annualRepeat) return row.memorialDate;
  const original = dayjs(row.memorialDate);
  const now = dayjs().startOf("day");
  let next = original.year(now.year());
  if (next.isBefore(now, "day")) next = next.add(1, "year");
  return next.format("YYYY-MM-DD");
}

const sorted = computed(() =>
  [...rows.value].sort((a, b) => (nextDate(a) < nextDate(b) ? -1 : 1))
);

const upcoming = computed(() =>
  sorted.value.filter(row => {
    const days = daysUntil(nextDate(row));
    return days !== null && days >= 0 && days <= 60;
  })
);

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getMemorialList({ current: 1, size: 100 });
    if (code === 0) rows.value = data.list ?? [];
  } finally {
    loading.value = false;
  }
}

// 添加 / 编辑都走独立页面（/me/memorial/edit），列表只负责跳转
function openCreate() {
  router.push("/me/memorial/edit");
}

function openEdit(row: MemorialVO) {
  router.push({
    path: "/me/memorial/edit",
    query: { id: String(row.id) }
  });
}

async function remove(row: MemorialVO) {
  const ok = await confirmAction(
    `删除纪念日「${row.title}」？`,
    "删除纪念日",
    "删除"
  );
  if (!ok) return;
  const { code } = await deleteMemorial(row.id);
  if (code === 0) {
    message("已删除", { type: "success" });
    load();
  }
}

function countdownText(row: MemorialVO) {
  const days = daysUntil(nextDate(row));
  if (days === null) return "—";
  if (days === 0) return "就是今天";
  if (days > 0) return `${days} 天后`;
  return `${Math.abs(days)} 天前`;
}

onMounted(load);
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">纪念日</h1>
        <p class="uc-subtitle">把重要的日子放在看得见的地方。</p>
      </div>
      <el-button type="primary" round :icon="Plus" @click="openCreate">
        添加纪念日
      </el-button>
    </div>

    <div v-loading="loading">
      <div v-if="upcoming.length" class="memorial-hero">
        <div class="memorial-hero-kicker">接下来</div>
        <div class="memorial-hero-title">{{ upcoming[0].title }}</div>
        <div class="memorial-hero-sub">
          {{ formatDate(nextDate(upcoming[0])) }} ·
          {{ countdownText(upcoming[0]) }}
        </div>
      </div>

      <div
        v-if="rows.length === 0"
        class="uc-card uc-empty"
        style="margin-top: 16px"
      >
        <div class="uc-empty-title">还没有纪念日</div>
        <p class="uc-empty-desc">生日、相识日、第一次旅行，都可以记在这里。</p>
        <el-button type="primary" round @click="openCreate"
          >添加第一个</el-button
        >
      </div>

      <div v-else class="memorial-grid">
        <article
          v-for="row in sorted"
          :key="row.id"
          class="uc-card memorial-card"
        >
          <div class="memorial-card-head">
            <span
              class="uc-pill"
              style="--pill-color: #ec4899; --pill-bg: rgb(236 72 153 / 10%)"
            >
              {{ TYPE_LABELS[row.type] || "其他" }}
            </span>
            <span class="lr-muted lr-num" style="font-size: 11.5px">
              {{ row.annualRepeat ? "每年" : "单次" }}
            </span>
          </div>
          <h3 class="memorial-card-title">{{ row.title }}</h3>
          <div class="memorial-card-date lr-num">
            {{ formatDate(row.memorialDate) }}
          </div>
          <div class="memorial-card-count">{{ countdownText(row) }}</div>
          <p v-if="row.remark" class="memorial-card-remark">{{ row.remark }}</p>
          <div class="memorial-card-actions">
            <el-button link type="primary" @click="openEdit(row)"
              >编辑</el-button
            >
            <el-button link type="danger" @click="remove(row)">删除</el-button>
          </div>
        </article>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.memorial-hero {
  padding: 26px 30px;
  color: #fff;
  background: linear-gradient(132deg, #be185d 0%, #ec4899 55%, #f472b6 100%);
  border-radius: 22px;
  box-shadow: 0 18px 40px -26px rgb(236 72 153 / 65%);
}

.memorial-hero-kicker {
  font-size: 12px;
  color: rgb(255 255 255 / 70%);
}

.memorial-hero-title {
  margin-top: 6px;
  font-size: 25px;
  font-weight: 650;
  letter-spacing: -0.01em;
}

.memorial-hero-sub {
  margin-top: 6px;
  font-size: 13px;
  color: rgb(255 255 255 / 80%);
}

.memorial-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-top: 16px;
}

.memorial-card {
  padding: 20px 22px;
}

.memorial-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.memorial-card-title {
  margin: 12px 0 0;
  font-size: 17px;
  font-weight: 650;
  color: var(--lr-ink);
}

.memorial-card-date {
  margin-top: 6px;
  font-size: 12.5px;
  color: var(--lr-ink-3);
}

.memorial-card-count {
  margin-top: 14px;
  font-size: 22px;
  font-weight: 650;
  color: #db2777;
  letter-spacing: -0.01em;
}

.memorial-card-remark {
  margin: 8px 0 0;
  font-size: 12px;
  line-height: 1.7;
  color: var(--lr-ink-3);
}

.memorial-card-actions {
  display: flex;
  gap: 6px;
  justify-content: flex-end;
  margin-top: 12px;
}

@media (width <= 1100px) {
  .memorial-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (width <= 720px) {
  .memorial-grid {
    grid-template-columns: 1fr;
  }
}
</style>
