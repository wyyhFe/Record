import { computed } from "vue";
import { authRevision, getToken } from "@/utils/auth";

/** 响应式登录态：token 写入/清除后立即触发 UI 更新。 */
export function useLoggedIn() {
  return computed(() => {
    // 依赖版本号，而不是只在挂载时读一次 cookie
    authRevision.value;
    return Boolean(getToken());
  });
}
