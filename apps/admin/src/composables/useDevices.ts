import { ref } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { getDevices, removeDevice, type DeviceVO } from "@/api/profile";

/**
 * 登录设备列表：拉取 + 移除设备。
 * C 端「登录历史」弹窗与后台「账号设置」共用，避免两处各写一套。
 */
export function useDevices() {
  const devices = ref<DeviceVO[]>([]);
  const loading = ref(false);

  async function load() {
    loading.value = true;
    try {
      const { code, data } = await getDevices();
      if (code === 0) devices.value = data ?? [];
    } finally {
      loading.value = false;
    }
  }

  async function remove(item: DeviceVO) {
    const ok = await confirmAction(
      `移除设备「${item.deviceName || item.id}」后，该设备需要重新登录。`,
      "移除设备",
      "移除"
    );
    if (!ok) return;
    const { code, message: msg } = await removeDevice(item.id);
    if (code === 0) {
      message("设备已移除", { type: "success" });
      await load();
    } else {
      message(userFacingError(msg, "移除失败，请稍后重试"), { type: "error" });
    }
  }

  return { devices, loading, load, remove };
}
