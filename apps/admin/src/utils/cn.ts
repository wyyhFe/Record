/**
 * 条件类名拼接（shadcn-vue / inspira-ui 组件里约定的 `cn` 工具）。
 *
 * 只做扁平化 + 过滤空值，不做 tailwind-merge：项目里没有引入冲突类合并的依赖，
 * 这里也尽量保持零依赖；确实需要覆盖类时由调用方保证顺序。
 */
export type ClassValue =
  | string
  | number
  | null
  | undefined
  | false
  | Record<string, unknown>
  | ClassValue[];

export function cn(...inputs: ClassValue[]): string {
  const classes: string[] = [];
  const walk = (value: ClassValue): void => {
    if (!value) {
      return;
    }
    if (Array.isArray(value)) {
      value.forEach(walk);
      return;
    }
    if (typeof value === "string" || typeof value === "number") {
      classes.push(String(value));
      return;
    }
    if (typeof value === "object") {
      Object.entries(value).forEach(([key, enabled]) => {
        if (enabled) {
          classes.push(key);
        }
      });
    }
  };
  inputs.forEach(walk);
  return classes.join(" ");
}
