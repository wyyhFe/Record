<script setup lang="ts">
import { computed } from "vue";
import { Moon, Sunny } from "@element-plus/icons-vue";
import { useTheme } from "@/composables/useTheme";

defineOptions({ name: "ThemeModeToggle" });

withDefaults(defineProps<{ small?: boolean }>(), { small: false });

const { isDark, setModeAnimated } = useTheme();

/** 当前实际观感：深色显示月亮（点击回浅色），浅色显示太阳（点击去深色）。 */
const currentIcon = computed(() => (isDark.value ? Moon : Sunny));

function toggle(event: MouseEvent) {
  setModeAnimated(isDark.value ? "light" : "dark", {
    x: event.clientX,
    y: event.clientY
  });
}
</script>

<template>
  <button
    :class="small ? 'uc-icon-btn' : 'lr-icon-btn'"
    type="button"
    :aria-label="isDark ? '切换为浅色' : '切换为深色'"
    @click="toggle"
  >
    <el-icon :size="small ? 15 : 17">
      <component :is="currentIcon" />
    </el-icon>
  </button>
</template>
