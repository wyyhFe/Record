import { defineStore } from "pinia";
import { ref } from "vue";
import { getPublicConfig } from "@/api/config";

export const useSiteConfigStore = defineStore("site-config", () => {
  const version = ref(0);
  const values = ref<Record<string, string>>({});
  const loaded = ref(false);

  /** 原始值（后台编辑用） */
  function raw(key: string): string {
    return values.value[key] ?? "";
  }

  /** 取纯文本配置值（备案号等），没配置返回空串 */
  function pick(key: string, fallback = ""): string {
    const text = values.value[key];
    return text === undefined || text === null ? fallback : text;
  }

  /** 开关类配置 */
  function bool(key: string, fallback = true): boolean {
    const text = (values.value[key] ?? "").toString().trim().toLowerCase();
    if (!text) return fallback;
    return !(text === "false" || text === "0" || text === "off");
  }

  let inFlight: Promise<boolean> | null = null;
  let failures = 0;
  let lastFailureAt = 0;

  /** 连续失败后进入退避，避免后端未部署新接口时反复 401 */
  function inBackoff(): boolean {
    return failures >= 3 && Date.now() - lastFailureAt < 5 * 60_000;
  }

  /** 拉取公开配置；版本未变化时不做任何替换，返回是否更新 */
  function fetchConfig(): Promise<boolean> {
    if (inFlight) return inFlight;
    if (inBackoff()) return Promise.resolve(false);
    inFlight = (async () => {
      try {
        const { code, data } = await getPublicConfig();
        if (code !== 0 || !data) return false;
        failures = 0;
        const sameVersion = loaded.value && data.version === version.value;
        if (sameVersion) return false;
        version.value = data.version ?? 0;
        values.value = { ...(data.values ?? {}) };
        loaded.value = true;
        return true;
      } catch {
        // 接口异常一律沿用默认值，不影响主流程
        failures += 1;
        lastFailureAt = Date.now();
        return false;
      } finally {
        inFlight = null;
      }
    })();
    return inFlight;
  }

  const timer = ref<number | undefined>(undefined);

  function onVisible() {
    if (!document.hidden) fetchConfig();
  }

  /** 30s 轮询 + 切回标签页立即拉一次（无感生效） */
  function startPolling(interval = 30_000) {
    if (timer.value) return;
    timer.value = window.setInterval(() => {
      if (!document.hidden) fetchConfig();
    }, interval);
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("focus", onVisible);
  }

  function stopPolling() {
    if (timer.value) {
      window.clearInterval(timer.value);
      timer.value = undefined;
    }
    document.removeEventListener("visibilitychange", onVisible);
    window.removeEventListener("focus", onVisible);
  }

  return {
    version,
    values,
    loaded,
    raw,
    pick,
    bool,
    load: fetchConfig,
    refreshIfChanged: fetchConfig,
    reload: fetchConfig,
    startPolling,
    stopPolling
  };
});
