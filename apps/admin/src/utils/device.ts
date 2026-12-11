const DEVICE_ID_KEY = "lr:device-id";

function generateDeviceId(): string {
  if (
    typeof crypto !== "undefined" &&
    typeof crypto.randomUUID === "function"
  ) {
    return crypto.randomUUID();
  }
  // 非 HTTPS 环境（如内网 http 调试）的兜底
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}-${Math.random()
    .toString(36)
    .slice(2, 10)}`;
}

/**
 * 浏览器端设备标识：首次生成后持久化。
 * 对应后端多端会话契约（record:session:{accountId}:{deviceId}），每台浏览器算一个设备。
 */
export function getDeviceId(): string {
  let deviceId = localStorage.getItem(DEVICE_ID_KEY);
  if (!deviceId) {
    deviceId = generateDeviceId();
    localStorage.setItem(DEVICE_ID_KEY, deviceId);
  }
  return deviceId;
}

/** 设备展示名（后端 sys_device.device_name，取 UA 里的浏览器标识，兜底短 UA） */
export function getDeviceName(): string {
  const ua = navigator.userAgent;
  const match = ua.match(/(Edg|Chrome|Safari|Firefox|OPR)\/[\d.]+/);
  const browser = match ? match[0] : ua.slice(0, 60);
  return `${browser} · ${navigator.platform || "Web"}`.slice(0, 120);
}
