import { usePermissionStoreHook } from "@/store/modules/permission";
import { useUserStoreHook } from "@/store/modules/user";
import { useShellStoreHook, type ShellMode } from "@/store/modules/shell";
import { getToken } from "@/utils/auth";

/** 用户/编辑者/管理员是否拥有管理台形态。 */
export function hasAdminShell(roles: string[] = []): boolean {
  return roles.includes("admin") || roles.includes("editor");
}

function menuLayout(item: any): ShellMode | undefined {
  const layout = item?.meta?.layout;
  return layout === "user" || layout === "admin" ? layout : undefined;
}

/**
 * 当前可见菜单里的第一个叶子路径。
 * mode=admin 时跳过 meta.layout=user 的 C 端页面；mode=user 时只取 C 端页面。
 */
export function firstMenuPath(mode?: ShellMode): string {
  const menus = usePermissionStoreHook().wholeMenus ?? [];
  const walk = (items: any[]): string => {
    for (const item of items) {
      if (item?.meta?.showLink === false) continue;
      if (mode && item?.path === "/") continue;
      if (mode) {
        const layout = menuLayout(item);
        // 未声明 layout 的菜单默认属于管理台；C 端只认显式 layout=user
        if (mode === "user" && layout !== "user") continue;
        if (mode === "admin" && layout === "user") continue;
      }
      if (Array.isArray(item.children) && item.children.length) {
        const child = walk(item.children);
        if (child) return child;
      } else if (item?.path) {
        return item.path;
      }
    }
    return "";
  };
  return walk(menus);
}

/**
 * 登录后 / 打开 `/` 时的落点：
 * - 访客 → 公开发现页
 * - 管理员 → 默认管理台；若本次会话切到了 C 端，则回 C 端
 * - 普通用户 → 自己的 C 端首页
 */
export function defaultEntryPath(): string {
  if (!getToken()) return "/explore";

  const userStore = useUserStoreHook();
  const shellStore = useShellStoreHook();
  if (!hasAdminShell(userStore.roles ?? [])) {
    return firstMenuPath("user") || "/me/home";
  }
  if (userStore.roles.includes("admin") && shellStore.mode === "user") {
    const userPath = firstMenuPath("user");
    if (userPath) return userPath;
  }
  return firstMenuPath("admin") || "/dashboard";
}
