/** 模块色：与 H5 设计 token 对齐，管理台只把它当细标识使用。 */
export const MODULE_COLORS: Record<string, string> = {
  diary: "#4f46e5",
  ledger: "#10b981",
  checkin: "#f59e0b",
  memorial: "#ec4899",
  knowledge: "#0ea5e9",
  ai: "#8b5cf6",
  ops: "#6d5df0",
  system: "#64748b",
  home: "#4f46e5"
};

export const MODULE_LABELS: Record<string, string> = {
  diary: "日记",
  ledger: "记账",
  checkin: "打卡",
  memorial: "纪念日",
  knowledge: "知识库",
  ai: "AI",
  ops: "运营",
  system: "系统",
  home: "总览"
};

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
  return MODULE_COLORS[moduleKeyOf(path)] ?? MODULE_COLORS.home;
}
