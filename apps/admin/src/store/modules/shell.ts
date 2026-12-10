import { defineStore } from "pinia";
import { store } from "../utils";

export type ShellMode = "admin" | "user";

const STORAGE_KEY = "lr-shell-mode";

/**
 * 管理员可切换排版：
 * - 默认 admin（管理台）；仅在当前浏览器会话内记住切换结果（sessionStorage）。
 * - 普通用户 / 访客忽略该偏好，始终使用 C 端形态。
 */
export const useShellStore = defineStore("lr-shell", {
  state: () => ({
    mode: (sessionStorage.getItem(STORAGE_KEY) === "user"
      ? "user"
      : "admin") as ShellMode
  }),
  actions: {
    setMode(mode: ShellMode) {
      this.mode = mode;
      sessionStorage.setItem(STORAGE_KEY, mode);
    },
    reset() {
      this.setMode("admin");
    }
  }
});

export function useShellStoreHook() {
  return useShellStore(store);
}
