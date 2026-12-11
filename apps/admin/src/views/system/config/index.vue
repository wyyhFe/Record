<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { formatDateTime } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import { getConfigList, saveConfigBatch, type ConfigItem } from "@/api/config";

defineOptions({ name: "SiteConfig" });

const GROUP_LABELS: Record<string, string> = {
  footer: "页脚",
  login: "登录"
};

const loading = ref(false);
const saving = ref(false);
const items = ref<ConfigItem[]>([]);
const activeGroup = ref("footer");

const draft = reactive<Record<string, any>>({});

function seedDraft() {
  Object.keys(draft).forEach(key => delete draft[key]);
  items.value.forEach(item => {
    if (item.valueType === "switch") {
      draft[item.configKey] =
        String(item.configValue ?? "true")
          .trim()
          .toLowerCase() !== "false";
    } else {
      draft[item.configKey] = item.configValue ?? "";
    }
  });
}

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getConfigList();
    if (code === 0) {
      items.value = data ?? [];
      seedDraft();
      if (!groups.value.includes(activeGroup.value)) {
        activeGroup.value = groups.value[0] ?? "footer";
      }
    }
  } finally {
    loading.value = false;
  }
}

const groups = computed(() =>
  Array.from(new Set(items.value.map(item => item.groupKey)))
);

const grouped = computed<Record<string, ConfigItem[]>>(() => {
  const map: Record<string, ConfigItem[]> = {};
  items.value.forEach(item => {
    (map[item.groupKey] ??= []).push(item);
  });
  return map;
});

const updatedAtLabel = computed(() => {
  const latest = items.value
    .map(item => item.updatedAt)
    .filter(Boolean)
    .sort()
    .at(-1);
  return latest ? formatDateTime(latest) : "";
});

async function save() {
  if (!items.value.length || saving.value) return;
  saving.value = true;
  try {
    const payload = items.value.map(item => {
      const value = draft[item.configKey];
      const text =
        item.valueType === "switch"
          ? value
            ? "true"
            : "false"
          : String(value ?? "");
      return { key: item.configKey, value: text };
    });

    const { code, message: msg } = await saveConfigBatch(payload);
    if (code !== 0) {
      message(userFacingError(msg, "保存失败，请检查填写内容后重试"), {
        type: "error"
      });
      return;
    }
    message("已保存，前台会自动更新", { type: "success" });
    await load();
  } catch (error: any) {
    message(userFacingError(error?.message, "保存失败，请稍后重试"), {
      type: "error"
    });
  } finally {
    saving.value = false;
  }
}

onMounted(load);
</script>

<template>
  <LrPage
    title="站点配置"
    description="这里维护备案号、建站日期与登录开关，保存后立即生效。"
  >
    <template #actions>
      <el-button
        v-perms="'config:update'"
        type="primary"
        :loading="saving"
        @click="save"
      >
        保存配置
      </el-button>
    </template>

    <div v-loading="loading" class="lr-surface config-surface">
      <LrEmpty v-if="!loading && items.length === 0" title="暂无配置项" />

      <el-tabs v-else v-model="activeGroup" class="config-tabs">
        <el-tab-pane
          v-for="group in groups"
          :key="group"
          :label="GROUP_LABELS[group] ?? group"
          :name="group"
        >
          <div class="config-form">
            <div
              v-for="item in grouped[group]"
              :key="item.configKey"
              class="config-row"
            >
              <div class="config-row-label">
                <b>{{ item.label }}</b>
                <span v-if="item.hint">{{ item.hint }}</span>
                <code>{{ item.configKey }}</code>
              </div>
              <div class="config-row-field">
                <el-switch
                  v-if="item.valueType === 'switch'"
                  v-model="draft[item.configKey]"
                />
                <el-date-picker
                  v-else-if="item.valueType === 'date'"
                  v-model="draft[item.configKey]"
                  type="date"
                  value-format="YYYY-MM-DD"
                  placeholder="选择日期"
                  class="config-input"
                />
                <el-input
                  v-else
                  v-model="draft[item.configKey]"
                  class="config-input"
                />
              </div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <p v-if="updatedAtLabel" class="config-updated">
      最后更新：{{ updatedAtLabel }}
    </p>
  </LrPage>
</template>

<style scoped lang="scss">
.config-surface {
  padding: 6px 18px 18px;
}

.config-tabs :deep(.el-tabs__header) {
  margin-bottom: 6px;
}

.config-form {
  display: flex;
  flex-direction: column;
}

.config-row {
  display: grid;
  grid-template-columns: minmax(200px, 260px) minmax(0, 1fr);
  gap: 28px;
  align-items: start;
  padding: 16px 0;
  border-bottom: 1px solid var(--lr-line);
}

.config-row:last-child {
  border-bottom: 0;
}

.config-row-label b {
  display: block;
  font-size: 13.5px;
  font-weight: 600;
  color: var(--lr-ink);
}

.config-row-label span {
  display: block;
  margin-top: 4px;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--lr-ink-3);
}

.config-row-label code {
  display: inline-block;
  margin-top: 6px;
  font-size: 10.5px;
  color: var(--lr-ink-4);
}

.config-row-field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.config-input {
  max-width: 620px;
}

.config-updated {
  margin: 14px 0 0;
  font-size: 11.5px;
  color: var(--lr-ink-4);
}
</style>
