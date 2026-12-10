<script setup lang="ts">
import { computed } from "vue";
import { useSiteConfigStore } from "@/store/modules/siteConfig";

defineOptions({ name: "AppFooter" });

const siteConfig = useSiteConfigStore();

const copyright = computed(() =>
  siteConfig.format("footer.copyright", "© {year} {site}")
);
const icp = computed(() => siteConfig.pick("footer.icp", ""));
const icpLink = computed(() =>
  siteConfig.pick("footer.icpLink", "https://beian.miit.gov.cn/")
);
const police = computed(() => siteConfig.pick("footer.police", ""));
</script>

<template>
  <footer class="lr-footer">
    <span>{{ copyright }}</span>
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
