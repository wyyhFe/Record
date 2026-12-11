<script setup lang="ts">
import { computed } from "vue";
import dayjs from "dayjs";
import { useSiteConfigStore } from "@/store/modules/siteConfig";

defineOptions({ name: "AppFooter" });

const siteConfig = useSiteConfigStore();

const copyright = computed(() => `© ${new Date().getFullYear()} Life Record`);
const icp = computed(() => siteConfig.pick("footer.icp"));
const icpLink = computed(() => siteConfig.pick("footer.icpLink"));
const police = computed(() => siteConfig.pick("footer.police"));

/** 建站日期在站点配置里维护，留空则不显示运行时长 */
const runningDays = computed(() => {
  const since = siteConfig.pick("footer.since");
  if (!since) return 0;
  const start = dayjs(since);
  if (!start.isValid()) return 0;
  const days = dayjs().startOf("day").diff(start.startOf("day"), "day");
  return days > 0 ? days : 0;
});
</script>

<template>
  <footer class="lr-footer">
    <span>{{ copyright }}</span>
    <template v-if="runningDays > 0">
      <span class="lr-footer-sep">·</span>
      <span>本站已运行 {{ runningDays }} 天</span>
    </template>
    <template v-if="icp">
      <span class="lr-footer-sep">·</span>
      <a :href="icpLink" target="_blank" rel="noopener noreferrer">{{ icp }}</a>
    </template>
    <template v-if="police">
      <span class="lr-footer-sep">·</span>
      <span>{{ police }}</span>
    </template>
  </footer>
</template>
