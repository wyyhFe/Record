/**
 * 模块色：统一从 config/theme.ts 取，避免第二份颜色定义。
 * 管理台只把它当细标识使用。
 */
import { MODULE_COLORS, MODULE_LABELS } from "@/config/theme";

export { MODULE_COLORS, MODULE_LABELS };

/** 按路由 path 推断模块 key。 */
export function moduleKeyOf(path?: string): string {
  if (!path) return "home";
  if (path.startsWith("/diary")) return "diary";
  if (path.startsWith("/ledger")) return "ledger";
  if (path.startsWith("/checkin")) return "checkin";
  if (path.startsWith("/memorial")) return "memorial";
  if (path.startsWith("/knowledge")) return "knowledge";
  if (path.startsWith("/ai")) return "ai";
  if (path.startsWith("/ops")) return "ops";
  if (path.startsWith("/system")) return "system";
  return "home";
}

export function moduleColorOf(path?: string): string {
  return MODULE_COLORS[moduleKeyOf(path) as keyof typeof MODULE_COLORS] ?? MODULE_COLORS.home;
}
