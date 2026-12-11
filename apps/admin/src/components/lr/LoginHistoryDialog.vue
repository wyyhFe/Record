<script setup lang="ts">
import { computed, watch } from "vue";
import { useDevices } from "@/composables/useDevices";
import DeviceList from "@/components/lr/DeviceList.vue";

defineOptions({ name: "LoginHistoryDialog" });

const props = defineProps<{ modelValue: boolean }>();
const emit = defineEmits<{ (e: "update:modelValue", value: boolean): void }>();

const visible = computed({
  get: () => props.modelValue,
  set: value => emit("update:modelValue", value)
});

const { devices, loading, load, remove } = useDevices();

watch(
  () => props.modelValue,
  value => {
    if (value) load();
  }
);
</script>

<template>
  <el-dialog
    v-model="visible"
    width="480px"
    align-center
    class="login-history-dialog"
  >
    <template #header>
      <div class="login-history-head">
        <span>登录历史</span>
        <span class="login-history-count">{{ devices.length }} 台</span>
      </div>
    </template>

    <DeviceList :devices="devices" :loading="loading" @remove="remove" />

    <template #footer>
      <span class="login-history-hint">
        移除设备后，该设备需要重新登录；当前设备不可移除。
      </span>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.login-history-head {
  display: flex;
  gap: 8px;
  align-items: baseline;
  font-size: 15px;
  font-weight: 600;
  color: var(--lr-ink);
}

.login-history-count {
  font-size: 11.5px;
  font-weight: 400;
  color: var(--lr-ink-3);
}

.login-history-hint {
  display: block;
  font-size: 11.5px;
  line-height: 1.7;
  color: var(--lr-ink-3);
  text-align: left;
}
</style>
