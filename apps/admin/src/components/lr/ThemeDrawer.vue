<script setup lang="ts">
import { computed } from "vue";
import { Check, Close, Monitor, Moon, Sunny } from "@element-plus/icons-vue";
import { useTheme, type ThemeMode } from "@/composables/useTheme";
import {
  useUiSettings,
  type MenuLayout,
  type TagsStyle
} from "@/composables/useUiSettings";

defineOptions({ name: "ThemeDrawer" });

const props = defineProps<{ modelValue: boolean }>();
const emit = defineEmits<{ (e: "update:modelValue", value: boolean): void }>();

const { state, presets, setMode, setPrimary, setGrey, setWeak, resetTheme } =
  useTheme();

const {
  menuLayout,
  showLogo,
  showTabs,
  tagsStyle,
  showFooter,
  tabsCache,
  setMenuLayout,
  setShowLogo,
  setShowTabs,
  setTagsStyle,
  setShowFooter,
  setTabsCache
} = useUiSettings();

const layoutOptions: Array<{ value: MenuLayout; label: string }> = [
  { value: "vertical", label: "纵向" },
  { value: "horizontal", label: "横向" },
  { value: "mix", label: "混合" }
];

const tagStyleOptions: Array<{ value: TagsStyle; label: string }> = [
  { value: "chrome", label: "Chrome" },
  { value: "card", label: "卡片" },
  { value: "smart", label: "简约" }
];

const visible = computed({
  get: () => props.modelValue,
  set: value => emit("update:modelValue", value)
});

const modes: Array<{
  value: ThemeMode;
  label: string;
  icon: typeof Sunny;
}> = [
  { value: "light", label: "浅色", icon: Sunny },
  { value: "dark", label: "深色", icon: Moon },
  { value: "system", label: "跟随系统", icon: Monitor }
];
</script>

<template>
  <!-- 管理台顶栏带 backdrop-filter，会截断 fixed 层的绘制，必须挂到 body -->
  <el-drawer v-model="visible" :with-header="false" append-to-body size="336px">
    <div class="theme-head">
      <div>
        <h3>外观设置</h3>
        <p>主题模式与配色保存在本机浏览器。</p>
      </div>
      <button
        class="lr-icon-btn"
        type="button"
        aria-label="关闭"
        @click="visible = false"
      >
        <el-icon :size="15"><Close /></el-icon>
      </button>
    </div>

    <section class="theme-block">
      <span class="theme-label">主题模式</span>
      <div class="theme-modes">
        <button
          v-for="item in modes"
          :key="item.value"
          type="button"
          class="theme-mode"
          :class="{ 'is-active': state.mode === item.value }"
          @click="setMode(item.value)"
        >
          <el-icon :size="16"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </button>
      </div>
    </section>

    <section class="theme-block">
      <span class="theme-label">主题色</span>
      <div class="theme-swatches">
        <button
          v-for="preset in presets"
          :key="preset.primary"
          type="button"
          class="theme-swatch"
          :class="{
            'is-active':
              state.primary.toLowerCase() === preset.primary.toLowerCase()
          }"
          :style="{ background: preset.primary }"
          :title="preset.name"
          :aria-label="preset.name"
          @click="setPrimary(preset.primary)"
        >
          <el-icon
            v-if="state.primary.toLowerCase() === preset.primary.toLowerCase()"
            :size="13"
          >
            <Check />
          </el-icon>
        </button>
      </div>
    </section>

    <section class="theme-block">
      <span class="theme-label">菜单布局</span>
      <div class="setting-seg">
        <button
          v-for="item in layoutOptions"
          :key="item.value"
          type="button"
          class="setting-seg-item"
          :class="{ 'is-active': menuLayout === item.value }"
          @click="setMenuLayout(item.value)"
        >
          {{ item.label }}
        </button>
      </div>

      <span class="theme-label setting-label-gap">页签风格</span>
      <div class="setting-seg">
        <button
          v-for="item in tagStyleOptions"
          :key="item.value"
          type="button"
          class="setting-seg-item"
          :class="{ 'is-active': tagsStyle === item.value }"
          :disabled="!showTabs"
          @click="setTagsStyle(item.value)"
        >
          {{ item.label }}
        </button>
      </div>

      <div class="theme-row setting-row-first">
        <div class="theme-row-text">
          <b>显示 Logo</b>
          <span>侧栏顶部的品牌区</span>
        </div>
        <el-switch
          :model-value="showLogo"
          @update:model-value="value => setShowLogo(Boolean(value))"
        />
      </div>
      <div class="theme-row">
        <div class="theme-row-text">
          <b>显示页签</b>
          <span>内容区上方的多页签条</span>
        </div>
        <el-switch
          :model-value="showTabs"
          @update:model-value="value => setShowTabs(Boolean(value))"
        />
      </div>
      <div class="theme-row">
        <div class="theme-row-text">
          <b>页签持久化</b>
          <span>刷新后保留已打开的页签</span>
        </div>
        <el-switch
          :model-value="tabsCache"
          @update:model-value="value => setTabsCache(Boolean(value))"
        />
      </div>
      <div class="theme-row">
        <div class="theme-row-text">
          <b>显示页脚</b>
          <span>内容区底部的版权行</span>
        </div>
        <el-switch
          :model-value="showFooter"
          @update:model-value="value => setShowFooter(Boolean(value))"
        />
      </div>
    </section>

    <section class="theme-block">
      <span class="theme-label">辅助模式</span>
      <div class="theme-row">
        <div class="theme-row-text">
          <b>灰色模式</b>
          <span>整站去色，适合长时间专注</span>
        </div>
        <el-switch
          :model-value="state.grey"
          @update:model-value="value => setGrey(Boolean(value))"
        />
      </div>
      <div class="theme-row">
        <div class="theme-row-text">
          <b>色弱模式</b>
          <span>反转配色，便于色觉差异用户</span>
        </div>
        <el-switch
          :model-value="state.weak"
          @update:model-value="value => setWeak(Boolean(value))"
        />
      </div>
    </section>

    <button class="theme-reset" type="button" @click="resetTheme">
      恢复默认外观
    </button>
  </el-drawer>
</template>

<style scoped lang="scss">
.theme-head {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  justify-content: space-between;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--lr-line);
}

.theme-head h3 {
  margin: 0;
  font-size: 17px;
  font-weight: 650;
  color: var(--lr-ink);
  letter-spacing: -0.01em;
}

.theme-head p {
  margin: 4px 0 0;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.theme-block {
  padding: 18px 0;
  border-bottom: 1px solid var(--lr-line);
}

.theme-label {
  display: block;
  margin-bottom: 10px;
  font-size: 12px;
  font-weight: 600;
  color: var(--lr-ink-3);
  letter-spacing: 0.02em;
}

.theme-modes {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
}

.theme-mode {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: center;
  padding: 12px 4px;
  font-size: 12px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius-sm);
  transition:
    border-color 140ms ease,
    color 140ms ease,
    background 140ms ease;
}

.theme-mode:hover {
  color: var(--lr-ink);
  border-color: var(--lr-line-strong);
}

.theme-mode.is-active {
  color: var(--lr-primary);
  background: var(--lr-primary-soft);
  border-color: var(--lr-primary);
}

.theme-swatches {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.setting-seg {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 6px;
  padding: 4px;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius-sm);
}

.setting-seg-item {
  height: 30px;
  font-size: 12px;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: 7px;
}

.setting-seg-item:hover {
  color: var(--lr-ink);
}

.setting-seg-item.is-active {
  color: var(--lr-primary);
  background: var(--lr-surface);
  box-shadow: 0 1px 2px rgb(20 23 42 / 8%);
}

.setting-seg-item:disabled {
  color: var(--lr-ink-4);
  cursor: not-allowed;
}

.setting-label-gap {
  margin-top: 16px;
}

.setting-row-first {
  margin-top: 10px;
}

.theme-swatch {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  color: #fff;
  cursor: pointer;
  border: 2px solid transparent;
  border-radius: 50%;
  box-shadow: 0 0 0 1px var(--lr-line);
  transition:
    transform 140ms ease,
    box-shadow 140ms ease;
}

.theme-swatch:hover {
  transform: scale(1.08);
}

.theme-swatch.is-active {
  box-shadow:
    0 0 0 2px var(--lr-surface),
    0 0 0 4px var(--lr-primary);
}

.theme-row {
  display: flex;
  gap: 12px;
  align-items: center;
  justify-content: space-between;
  padding: 8px 0;
}

.theme-row-text b {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: var(--lr-ink);
}

.theme-row-text span {
  display: block;
  margin-top: 3px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.theme-reset {
  width: 100%;
  height: 38px;
  margin-top: 20px;
  font-size: 12.5px;
  font-weight: 600;
  color: var(--lr-ink-2);
  cursor: pointer;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius-sm);
}

.theme-reset:hover {
  color: var(--lr-ink);
  border-color: var(--lr-line-strong);
}
</style>
