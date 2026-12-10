<script setup lang="ts">
import { userFacingError } from "@/utils/errors";
import { computed, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowRight, Refresh } from "@element-plus/icons-vue";
import { useLoggedIn } from "@/composables/useLoggedIn";
import { useUserStoreHook } from "@/store/modules/user";
import { useSiteConfigStore } from "@/store/modules/siteConfig";
import { formatDate, formatMonthDay } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import LrIcon from "@/components/lr/LrIcon.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import { getDiaryHall, type DiaryVO } from "@/api/diary";

defineOptions({ name: "Explore" });

const route = useRoute();
const router = useRouter();
const userStore = useUserStoreHook();
const siteConfig = useSiteConfigStore();

const welcome = computed(() =>
  siteConfig.pick("explore.welcome", "Hello 👋 我是")
);
const exploreTitle = computed(() => siteConfig.pick("explore.title", ""));
const exploreSubtitle = computed(() => siteConfig.pick("explore.subtitle", ""));
const exploreQuote = computed(() => siteConfig.pick("explore.quote", ""));
const exploreFooterMeta = computed(() =>
  siteConfig.pick("explore.footerMeta", "")
);

const loggedIn = useLoggedIn();
const isAdmin = computed(
  () => loggedIn.value && userStore.roles.includes("admin")
);
const displayName = computed(
  () => userStore.nickname || userStore.username || "记录者"
);

const loading = ref(false);
const error = ref("");
const diaries = ref<DiaryVO[]>([]);
const total = ref(0);

const heroName = computed(() =>
  loggedIn.value ? displayName.value : "记录者"
);

const heroAvatar = computed(() =>
  loggedIn.value && userStore.avatar ? resolveImage(userStore.avatar) : ""
);

async function loadHall() {
  loading.value = true;
  error.value = "";
  try {
    const { code, data, message } = await getDiaryHall({
      current: 1,
      size: 9
    });
    if (code === 0) {
      diaries.value = data.list ?? [];
      total.value = Number(data.total ?? 0);
    } else {
      error.value = message || "公开日记加载失败";
    }
  } catch (e: any) {
    error.value = userFacingError(e?.message, "公开日记加载失败，请稍后重试");
  } finally {
    loading.value = false;
  }
}

function openLogin() {
  router.push({
    path: "/explore",
    query: { ...route.query, login: "1" }
  });
}

function primaryAction() {
  if (!loggedIn.value) {
    openLogin();
    return;
  }
  router.push(isAdmin.value ? "/dashboard" : "/me/home");
}

const primaryLabel = computed(() => {
  if (!loggedIn.value) return "登录，开始记录";
  return isAdmin.value ? "进入管理台" : "进入我的记录";
});

function goMine() {
  router.push("/me/home");
}

function scrollToDiaries() {
  document
    .getElementById("public-diaries")
    ?.scrollIntoView({ behavior: "smooth" });
}

const detailVisible = ref(false);
const detail = ref<DiaryVO | null>(null);

function openDetail(item: DiaryVO) {
  detail.value = item;
  detailVisible.value = true;
}

const MODULES = [
  {
    name: "日记",
    icon: "ep:notebook",
    color: "#4f46e5",
    desc: "文字、图片、心情与足迹，按日期归档。"
  },
  {
    name: "记账",
    icon: "ep:wallet",
    color: "#10b981",
    desc: "多账本、标签与月度统计，看清钱去了哪里。"
  },
  {
    name: "打卡",
    icon: "ep:checked",
    color: "#f59e0b",
    desc: "习惯任务、连续天数与热力图，保持节奏。"
  },
  {
    name: "纪念日",
    icon: "ep:calendar",
    color: "#ec4899",
    desc: "生日、相识日与节日，提前收到提醒。"
  },
  {
    name: "知识库",
    icon: "ep:collection",
    color: "#0ea5e9",
    desc: "文档整理与问答，让资料可检索。"
  }
];

onMounted(loadHall);
</script>

<template>
  <div class="uc-page explore">
    <section class="explore-hero">
      <div class="explore-portrait">
        <img v-if="heroAvatar" :src="heroAvatar" alt="" />
        <span v-else>{{ heroName.slice(0, 1) }}</span>
      </div>

      <div class="explore-copy">
        <div class="explore-hello">
          {{ welcome }} <em>{{ heroName }}</em>
        </div>
        <h1 class="explore-title">{{ exploreTitle }}</h1>
        <p v-if="exploreSubtitle" class="explore-lead">
          {{ exploreSubtitle }}
        </p>

        <div class="explore-actions">
          <el-button type="primary" round size="large" @click="primaryAction">
            {{ primaryLabel }}
            <el-icon style="margin-left: 4px"><ArrowRight /></el-icon>
          </el-button>
          <el-button v-if="loggedIn" round size="large" @click="goMine">
            我的记录
          </el-button>
          <el-button v-else round size="large" @click="scrollToDiaries">
            先看看公开日记
          </el-button>
        </div>

        <div class="explore-meta">
          <span v-if="loggedIn">已登录 · {{ displayName }}</span>
          <span v-else>无需登录即可浏览公开日记</span>
          <span class="explore-meta-dot">·</span>
          <span>{{ total }} 篇公开日记</span>
        </div>
      </div>
    </section>

    <section id="public-diaries" class="explore-section">
      <header class="explore-section-head">
        <div>
          <div class="explore-section-title">公开日记</div>
          <div class="explore-section-sub">
            由记录者选择公开的片段；登录后可以看自己的全部记录。
          </div>
        </div>
        <el-button :icon="Refresh" :loading="loading" @click="loadHall">
          刷新
        </el-button>
      </header>

      <div v-loading="loading">
        <LrEmpty
          v-if="!loading && diaries.length === 0"
          title="还没有公开日记"
          description="登录后写下第一篇，或者把它设为公开。"
        >
          <template #action>
            <el-button v-if="!loggedIn" type="primary" round @click="openLogin">
              登录开始记录
            </el-button>
          </template>
        </LrEmpty>

        <div v-else class="explore-grid">
          <article
            v-for="item in diaries"
            :key="item.id"
            class="explore-card"
            @click="openDetail(item)"
          >
            <div class="explore-card-head">
              <span class="explore-author">
                <span class="explore-author-avatar">
                  <img
                    v-if="item.authorAvatar"
                    :src="resolveImage(item.authorAvatar)"
                    alt=""
                  />
                  <span v-else>{{
                    (item.authorNickname || "记").slice(0, 1)
                  }}</span>
                </span>
                <span class="explore-author-name">
                  {{ item.authorNickname || "匿名记录者" }}
                </span>
              </span>
              <span class="explore-card-date lr-num">
                {{ formatMonthDay(item.recordDate) }}
              </span>
            </div>
            <h3 class="explore-card-title">{{ item.title }}</h3>
            <p class="explore-card-excerpt">{{ item.content }}</p>
            <div class="explore-card-foot">
              <span v-if="item.mood" class="explore-mood">{{ item.mood }}</span>
              <span v-if="item.locationName" class="explore-location">
                {{ item.locationName }}
              </span>
              <span style="flex: 1" />
              <span class="explore-card-more">阅读</span>
            </div>
          </article>
        </div>

        <p v-if="error" class="explore-error">{{ error }}</p>
      </div>
    </section>

    <section class="explore-section">
      <header class="explore-section-head">
        <div>
          <div class="explore-section-title">记录些什么</div>
          <div class="explore-section-sub">
            每个模块都可以独立使用，也可以互相引用。
          </div>
        </div>
      </header>

      <div class="explore-modules">
        <div
          v-for="module in MODULES"
          :key="module.name"
          class="explore-module"
        >
          <span
            class="explore-module-icon"
            :style="{
              color: module.color,
              background: `${module.color}14`
            }"
          >
            <LrIcon :name="module.icon" :size="18" />
          </span>
          <div class="explore-module-name">{{ module.name }}</div>
          <div class="explore-module-desc">{{ module.desc }}</div>
        </div>
      </div>
    </section>

    <footer class="explore-footer">
      <div v-if="exploreQuote" class="explore-quote">“{{ exploreQuote }}”</div>
      <div class="explore-footer-meta">
        {{ exploreFooterMeta }}
        <template v-if="!loggedIn"> · <a @click="openLogin">登录</a></template>
      </div>
    </footer>

    <el-drawer v-model="detailVisible" size="540px" title="公开日记">
      <template v-if="detail">
        <div class="explore-detail-meta">
          <span class="explore-author-avatar" style="width: 28px; height: 28px">
            <img
              v-if="detail.authorAvatar"
              :src="resolveImage(detail.authorAvatar)"
              alt=""
            />
            <span v-else>{{
              (detail.authorNickname || "记").slice(0, 1)
            }}</span>
          </span>
          <span>{{ detail.authorNickname || "匿名记录者" }}</span>
          <span class="explore-meta-dot">·</span>
          <span class="lr-num">{{ formatDate(detail.recordDate) }}</span>
        </div>
        <h2 class="explore-detail-title">{{ detail.title }}</h2>
        <div class="explore-detail-content">{{ detail.content }}</div>
        <div v-if="detail.locationName" class="explore-detail-location">
          {{ detail.locationName }}
        </div>
        <el-button
          v-if="!loggedIn"
          type="primary"
          round
          style="margin-top: 18px"
          @click="openLogin"
        >
          登录后记录自己的日子
        </el-button>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped lang="scss">
.explore {
  max-width: 1120px;
}

.explore-hero {
  position: relative;
  display: grid;
  grid-template-columns: 190px minmax(0, 1fr);
  gap: 54px;
  align-items: center;
  padding: 48px 0 64px;
}

.explore-hero::before {
  position: absolute;
  inset: -40px -60px 0 -40px;
  pointer-events: none;
  content: "";
  background-image: radial-gradient(rgb(79 70 229 / 14%) 1px, transparent 1px);
  background-size: 18px 18px;
  mask-image: radial-gradient(ellipse at 30% 40%, #000 0 30%, transparent 68%);
}

.explore-portrait {
  position: relative;
  display: grid;
  place-items: center;
  width: 190px;
  height: 210px;
  overflow: hidden;
  font-size: 54px;
  font-weight: 650;
  color: #fff;
  background:
    radial-gradient(
      120% 120% at 20% 10%,
      rgb(255 255 255 / 45%),
      transparent 45%
    ),
    linear-gradient(145deg, #4f46e5 0%, #7c6cf2 55%, #b5a9ff 100%);
  border-radius: 26px;
  box-shadow: 0 24px 50px -34px rgb(79 70 229 / 70%);
}

.explore-portrait img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.explore-copy {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.explore-hello {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: baseline;
  font-size: 32px;
  font-weight: 400;
  color: var(--lr-primary);
  font-family: Georgia, "Times New Roman", serif;
  font-style: italic;
}

.explore-hello em {
  font-family: var(--el-font-family);
  font-size: 24px;
  font-style: normal;
  font-weight: 500;
  color: var(--lr-ink);
}

.explore-title {
  margin: 14px 0 0;
  font-size: 42px;
  font-weight: 650;
  line-height: 1.3;
  color: var(--lr-ink);
  letter-spacing: -0.02em;
}

.explore-lead {
  max-width: 560px;
  margin: 16px 0 0;
  font-size: 14.5px;
  line-height: 1.9;
  color: var(--lr-ink-2);
}

.explore-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 26px;
}

.explore-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  align-items: center;
  margin-top: 18px;
  font-size: 12px;
  color: var(--lr-ink-3);
}

.explore-meta-dot {
  opacity: 0.5;
}

.explore-section {
  padding: 30px 0;
  border-top: 1px solid var(--lr-line);
}

.explore-section-head {
  display: flex;
  gap: 18px;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 18px;
}

.explore-section-title {
  font-size: 19px;
  font-weight: 650;
  color: var(--lr-ink);
  letter-spacing: -0.01em;
}

.explore-section-sub {
  margin-top: 5px;
  font-size: 12.5px;
  color: var(--lr-ink-3);
}

.explore-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.explore-card {
  display: flex;
  flex-direction: column;
  padding: 18px;
  cursor: pointer;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: 18px;
  transition:
    transform 160ms ease,
    box-shadow 160ms ease;
}

.explore-card:hover {
  box-shadow: 0 16px 34px -26px rgb(26 26 34 / 42%);
  transform: translateY(-2px);
}

.explore-card-head {
  display: flex;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
}

.explore-author {
  display: flex;
  gap: 7px;
  align-items: center;
  min-width: 0;
}

.explore-author-avatar {
  display: grid;
  flex: 0 0 auto;
  place-items: center;
  width: 24px;
  height: 24px;
  overflow: hidden;
  font-size: 10px;
  font-weight: 600;
  color: #fff;
  background: linear-gradient(135deg, #4f46e5, #8b7bf5);
  border-radius: 50%;
}

.explore-author-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.explore-author-name {
  overflow: hidden;
  font-size: 11.5px;
  color: var(--lr-ink-3);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore-card-date {
  flex: 0 0 auto;
  font-size: 11px;
  color: var(--lr-ink-3);
}

.explore-card-title {
  margin: 12px 0 0;
  overflow: hidden;
  font-size: 15px;
  font-weight: 650;
  color: var(--lr-ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.explore-card-excerpt {
  display: -webkit-box;
  margin: 8px 0 0;
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.75;
  color: var(--lr-ink-2);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 3;
}

.explore-card-foot {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-top: 14px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.explore-mood {
  font-size: 14px;
}

.explore-card-more {
  color: var(--lr-primary);
}

.explore-error {
  margin: 12px 0 0;
  font-size: 12px;
  color: var(--lr-danger);
}

.explore-modules {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}

.explore-module {
  padding: 16px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: 16px;
}

.explore-module-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 11px;
}

.explore-module-name {
  margin-top: 10px;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lr-ink);
}

.explore-module-desc {
  margin-top: 5px;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--lr-ink-3);
}

.explore-footer {
  padding: 42px 0 24px;
  text-align: center;
  border-top: 1px solid var(--lr-line);
}

.explore-quote {
  font-family: Georgia, "Times New Roman", serif;
  font-size: 18px;
  font-style: italic;
  color: var(--lr-ink-2);
}

.explore-footer-meta {
  margin-top: 10px;
  font-size: 11.5px;
  color: var(--lr-ink-4);
}

.explore-footer-meta a {
  color: var(--lr-primary);
  cursor: pointer;
}

.explore-detail-meta {
  display: flex;
  gap: 8px;
  align-items: center;
  font-size: 12px;
  color: var(--lr-ink-3);
}

.explore-detail-title {
  margin: 14px 0 0;
  font-size: 23px;
  font-weight: 650;
  line-height: 1.4;
  color: var(--lr-ink);
}

.explore-detail-content {
  padding-top: 16px;
  margin-top: 16px;
  font-size: 14.5px;
  line-height: 1.95;
  color: var(--lr-ink);
  white-space: pre-wrap;
  border-top: 1px solid #f0f1f6;
}

.explore-detail-location {
  margin-top: 14px;
  font-size: 12px;
  color: var(--lr-ink-3);
}

@media (width <= 1100px) {
  .explore-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .explore-modules {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (width <= 820px) {
  .explore-hero {
    grid-template-columns: 1fr;
    gap: 24px;
    padding: 16px 0 40px;
  }

  .explore-portrait {
    width: 96px;
    height: 96px;
    font-size: 34px;
    border-radius: 22px;
  }

  .explore-title {
    font-size: 30px;
  }

  .explore-hello {
    font-size: 26px;
  }

  .explore-hello em {
    font-size: 20px;
  }

  .explore-grid {
    grid-template-columns: 1fr;
  }

  .explore-modules {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
