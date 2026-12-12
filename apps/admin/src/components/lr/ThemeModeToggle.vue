<script setup lang="ts">
import { computed } from "vue";
import { Monitor, Moon, Sunny } from "@element-plus/icons-vue";
import { useTheme } from "@/composables/useTheme";

defineOptions({ name: "ThemeModeToggle" });

withDefaults(defineProps<{ small?: boolean; rail?: boolean }>(), {
  small: false,
  rail: false
});

const { state, setModeAnimated } = useTheme();

const MODE_ORDER = ["light", "dark", "system"] as const;
const MODE_LABELS = {
  light: "浅色",
  dark: "深色",
  system: "跟随系统"
} as const;

/** 浅色=太阳，深色=月亮，跟随系统=显示器；图标反映的是当前模式而不是实际观感 */
const currentIcon = computed(() => {
  if (state.mode === "dark") return Moon;
  if (state.mode === "system") return Monitor;
  return Sunny;
});

const nextMode = computed(
  () => MODE_ORDER[(MODE_ORDER.indexOf(state.mode) + 1) % MODE_ORDER.length]
);
const hint = computed(
  () =>
    `主题：${MODE_LABELS[state.mode]}，点击切换为${MODE_LABELS[nextMode.value]}`
);

function toggle(event: MouseEvent) {
  setModeAnimated(nextMode.value, {
    x: event.clientX,
    y: event.clientY
  });
}
</script>

<template>
  <button
    :class="
      rail
        ? 'uc-rail-item uc-rail-action'
        : small
          ? 'uc-icon-btn'
          : 'lr-icon-btn'
    "
    type="button"
    :aria-label="hint"
    :title="rail ? undefined : hint"
    @click="toggle"
  >
    <template v-if="rail">
      <span class="uc-rail-icon">
        <el-icon :size="18"><component :is="currentIcon" /></el-icon>
      </span>
      <span class="uc-rail-label">主题</span>
    </template>
    <el-icon v-else :size="small ? 15 : 17">
      <component :is="currentIcon" />
    </el-icon>
  </button>
</template>
