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
 * 实施后可按观感微调（更橙 #EA580C / 陶土 #C2603F）。
 */
export const DEFAULT_THEME: ThemeState = {
  mode: "light",
  primary: "#D97706",
  grey: false,
  weak: false
};

/**
 * 预设色板：暖色系在首位，保留原有冷色供切换。
 * 切换器从这里渲染色点，新增预设只改这里。
 */
export const THEME_PRESETS: ThemePreset[] = [
  { name: "琥珀", primary: "#D97706" },
  { name: "焦橙", primary: "#EA580C" },
  { name: "陶土", primary: "#C2603F" },
  { name: "靛蓝", primary: "#4F46E5" },
  { name: "紫罗兰", primary: "#7C3AED" },
  { name: "玫红", primary: "#EC4899" },
  { name: "朱砂", primary: "#E5484D" },
  { name: "青蓝", primary: "#0EA5E9" },
  { name: "翡翠", primary: "#10B981" },
  { name: "石墨", primary: "#334155" }
];

/**
 * 派生规则参数（纯数据）：主色 → 各类派生色的混合目标与权重。
 * 权重 0..1，越大越接近 target。派生层据此计算，不在组件里写死色阶。
 */
export const DERIVE_RULES = {
  /** 软底：主色向背景白/黑混合后的半透明底。 */
  soft: { lightTarget: "#FFFFFF", darkTarget: "#000000", lightWeight: 0.9, darkWeight: 0.78 },
  /** 按压深阶：主色向白/黑混合。 */
  strong: { lightTarget: "#000000", darkTarget: "#FFFFFF", lightWeight: 0.16, darkWeight: 0.18 },
  /** 渐变亮阶（--lr-primary-glow）：主色向白混合，用于品牌渐变的高光端。 */
  glow: { lightTarget: "#FFFFFF", darkTarget: "#FFFFFF", lightWeight: 0.25, darkWeight: 0.2 },
  /** 侧栏染色面（--lr-rail-bg）：主色向背景色混合，得到极淡的染色面，跟随主色变化。 */
  rail: { lightTarget: "#F4F5F9", darkTarget: "#0E1017", lightWeight: 0.94, darkWeight: 0.9 },
  /** 侧栏描边：染色面再向主色靠一点，形成细微分隔。 */
  railLine: { lightTarget: "#F4F5F9", darkTarget: "#0E1017", lightWeight: 0.82, darkWeight: 0.8 }
} as const;

/** 语义色（固定，不随主题变）。与 design.scss :root 默认值一致。 */
export const SEMANTIC_COLORS = {
  success: "#0E9F6E",
  warning: "#D97706",
  danger: "#E5484D",
  info: "#0EA5E9"
} as const;

/** 模块标识色（固定，各模块彼此区分，不纳入主题切换）。与 moduleColor.ts / design.scss 对齐。 */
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

/**
 * 磨砂玻璃参数（纯数据，派生层与样式共用口径）。
 * design.scss 用这些值定义 :root 默认，组件读变量。
 */
export const GLASS = {
  /** backdrop-filter 的模糊与饱和。 */
  blur: "16px",
  saturate: "1.4",
  /** 面板不透明度（浅色/深色）。 */
  lightOpacity: 0.78,
  darkOpacity: 0.72
} as const;
