import { ref } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import {
  getDevices,
  removeDevice,
  cleanUnknownDevices,
  type DeviceVO
} from "@/api/profile";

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

  /** 清理早期遗留的无设备名记录（一次请求删完，保留当前设备） */
  async function cleanUnknown() {
    const count = devices.value.filter(
      item => !item.deviceName && !item.current
    ).length;
    if (count === 0) {
      message("没有需要清理的历史设备", { type: "info" });
      return;
    }
    const ok = await confirmAction(
      `将移除 ${count} 条没有设备名的历史记录，当前设备保留。`,
      "清理历史设备",
      "清理"
    );
    if (!ok) return;
    const { code, data, message: msg } = await cleanUnknownDevices();
    if (code === 0) {
      message(`已清理 ${data ?? count} 条历史设备`, { type: "success" });
      await load();
    } else {
      message(userFacingError(msg, "清理失败，请稍后重试"), { type: "error" });
    }
  }

  return { devices, loading, load, remove, cleanUnknown };
}
