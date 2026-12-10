<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { getAdminAccounts, type AccountOption } from "@/api/admin";
import { useUserStoreHook } from "@/store/modules/user";

defineOptions({ name: "LrAccountSelect" });

const props = withDefaults(
  defineProps<{
    modelValue?: string;
    width?: number;
  }>(),
  { modelValue: "", width: 230 }
);
const emit = defineEmits<{ (e: "update:modelValue", value: string): void }>();

const userStore = useUserStoreHook();
const loading = ref(false);
const options = ref<AccountOption[]>([]);

const mergedOptions = computed<AccountOption[]>(() => {
  const list = [...options.value];
  if (
    userStore.accountId &&
    !list.some(item => String(item.id) === String(userStore.accountId))
  ) {
    list.unshift({
      id: String(userStore.accountId),
      nickname: `${userStore.nickname || "我"}`,
      status: "ENABLED"
    });
  }
  return list;
});

async function load(keyword = "") {
  loading.value = true;
  try {
    const { code, data } = await getAdminAccounts({ keyword, limit: 80 });
    if (code === 0) options.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

function onChange(value: string) {
  emit("update:modelValue", value);
}

onMounted(async () => {
  await load();
  if (!props.modelValue && userStore.accountId) {
    emit("update:modelValue", String(userStore.accountId));
  }
});
</script>

<template>
  <el-select
    :model-value="modelValue"
    filterable
    :loading="loading"
    placeholder="选择账号"
    :style="{ width: `${width}px` }"
    @update:model-value="onChange"
    @visible-change="visible => visible && load()"
  >
    <el-option
      v-for="item in mergedOptions"
      :key="item.id"
      :label="item.nickname || `账号 ${item.id}`"
      :value="String(item.id)"
    >
      <div class="lr-row" style="justify-content: space-between; gap: 12px">
        <span>{{ item.nickname || "未命名账号" }}</span>
        <span class="lr-muted lr-num" style="font-size: 11.5px">
          #{{ String(item.id).slice(-6) }}
        </span>
      </div>
    </el-option>
  </el-select>
</template>
