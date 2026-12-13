/**
 * 后台主题配置 —— 颜色的唯一默认来源（配置层）。
 *
 * 三层解耦：
 * - 配置层（本文件）：默认主题 + 预设色板 + 派生规则参数 + 静态色常量。
 * - 派生层（composables/useTheme.ts）：读本配置 → 算派生色 → 写 CSS 变量。
 * - 表现层（design.scss / 各组件）：只读 --lr-* / --el-* 变量，不 import 本文件。
 *
 * 换主题 = 改 state.primary/mode，派生层重算变量，组件零改动。
 * 新增预设 / 调整派生权重 / 改默认色，都只动本文件。
 */

export type ThemeMode = "light" | "dark" | "system";

export interface ThemePreset {
  name: string;
  primary: string;
}

export interface ThemeState {
  mode: ThemeMode;
  primary: string;
  grey: boolean;
  weak: boolean;
}

/** localStorage 持久化键。 */
export const THEME_STORAGE_KEY = "lr-theme";

/**
 * 默认主题：暖色为底（琥珀）。
 * 实施后可按观感微调（更橙 #EA580C / 陶土 #B9663F）。
 */
export const DEFAULT_THEME: ThemeState = {
  mode: "light",
  primary: "#D97706",
  grey: false,
  weak: false
};

/**
 * 预设色板（沿用上一版顺序，已去掉玫红与翡翠）。
 * 切换器从这里渲染色点，新增预设只改这里。
 */
export const THEME_PRESETS: ThemePreset[] = [
  { name: "靛蓝", primary: "#4F46E5" },
  { name: "石墨", primary: "#334155" },
  { name: "紫罗兰", primary: "#7C3AED" },
  { name: "朱砂", primary: "#E5484D" },
  { name: "琥珀", primary: "#D97706" },
  { name: "青蓝", primary: "#0EA5E9" }
];

/**
 * 派生规则参数（纯数据）：主色 → 各类派生色的混合目标与权重。
 * 权重 0..1，越大越接近 target。派生层据此计算，不在组件里写死色阶。
 * 说明：页面底色/卡片层/侧栏都带一点主色晕染（权重 0.83~0.99），
 * 换主题时整站（含内容区与侧栏）的冷暖会一起变化。
 */
export const DERIVE_RULES = {
  /** 软底：悬停/选中态的浅底。 */
  soft: {
    lightTarget: "#FFFFFF",
    darkTarget: "#000000",
    lightWeight: 0.9,
    darkWeight: 0.78
  },
  /** 按压深阶。 */
  strong: {
    lightTarget: "#000000",
    darkTarget: "#FFFFFF",
    lightWeight: 0.16,
    darkWeight: 0.18
  },
  /** 渐变亮阶（--lr-primary-glow）。 */
  glow: {
    lightTarget: "#FFFFFF",
    darkTarget: "#FFFFFF",
    lightWeight: 0.25,
    darkWeight: 0.2
  }
} as const;

/** 语义色（固定，不随主题变）。与 design.scss :root 默认值一致。 */
export const SEMANTIC_COLORS = {
  success: "#0E9F6E",
  warning: "#D97706",
  danger: "#E5484D",
  info: "#0EA5E9"
} as const;

/** 模块标识色（固定，各模块彼此区分，不纳入主题切换）。 */
export const MODULE_COLORS = {
  diary: "#4F46E5",
  checkin: "#F59E0B",
  memorial: "#EC4899",
  knowledge: "#0EA5E9",
  ai: "#8B5CF6",
  ops: "#6D5DF0",
  system: "#64748B",
  home: "#4F46E5"
} as const;

/** 模块展示名。 */
export const MODULE_LABELS: Record<string, string> = {
  diary: "日记",
  checkin: "打卡",
  memorial: "纪念日",
  knowledge: "知识库",
  ai: "AI",
  ops: "运营",
  system: "系统",
  home: "总览"
};

/**
 * 磨砂玻璃参数（纯数据，派生层与样式共用口径）。
 */
export const GLASS = {
  blur: "16px",
  saturate: "1.4",
  lightOpacity: 0.82,
  darkOpacity: 0.72
} as const;
