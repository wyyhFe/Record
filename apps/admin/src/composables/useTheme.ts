import { computed, reactive, ref, watch } from "vue";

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

/** 与设计系统同源的品牌色板，保留 pure-admin 时期的主题色切换能力 */
export const THEME_PRESETS: ThemePreset[] = [
  { name: "靛蓝", primary: "#4F46E5" },
  { name: "石墨", primary: "#334155" },
  { name: "紫罗兰", primary: "#7C3AED" },
  { name: "玫红", primary: "#EC4899" },
  { name: "朱砂", primary: "#E5484D" },
  { name: "琥珀", primary: "#D97706" },
  { name: "青蓝", primary: "#0EA5E9" },
  { name: "翡翠", primary: "#10B981" }
];

const STORAGE_KEY = "lr-theme";
const DEFAULT_THEME: ThemeState = {
  mode: "light",
  primary: "#4F46E5",
  grey: false,
  weak: false
};

function loadTheme(): ThemeState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return { ...DEFAULT_THEME };
    const parsed = JSON.parse(raw);
    const mode: ThemeMode = ["light", "dark", "system"].includes(parsed.mode)
      ? parsed.mode
      : "light";
    return {
      mode,
      primary:
        typeof parsed.primary === "string"
          ? parsed.primary
          : DEFAULT_THEME.primary,
      grey: Boolean(parsed.grey),
      weak: Boolean(parsed.weak)
    };
  } catch {
    return { ...DEFAULT_THEME };
  }
}

const state = reactive<ThemeState>(loadTheme());

const media =
  typeof window === "undefined"
    ? null
    : window.matchMedia("(prefers-color-scheme: dark)");

const systemDark = ref(Boolean(media?.matches));

function hexToRgb(hex: string): [number, number, number] {
  const value = hex.replace("#", "");
  const full =
    value.length === 3
      ? value
          .split("")
          .map(char => char + char)
          .join("")
      : value;
  const int = Number.parseInt(full, 16);
  return [(int >> 16) & 255, (int >> 8) & 255, int & 255];
}

/** 按权重把主色向目标色混合，用于生成 Element Plus 的 light-N / dark-2 色阶 */
function mixColor(color: string, target: string, weight: number): string {
  const [r1, g1, b1] = hexToRgb(color);
  const [r2, g2, b2] = hexToRgb(target);
  const channel = (a: number, b: number) => Math.round(a + (b - a) * weight);
  return `rgb(${channel(r1, r2)} ${channel(g1, g2)} ${channel(b1, b2)})`;
}

function resolveDark(): boolean {
  return state.mode === "dark" || (state.mode === "system" && systemDark.value);
}

/** 把当前主题状态写到 <html> 上：暗色类、辅助模式和色阶变量 */
function applyTheme() {
  const root = document.documentElement;
  const dark = resolveDark();
  const [r, g, b] = hexToRgb(state.primary);

  root.classList.toggle("dark", dark);
  root.classList.toggle("html-grey", state.grey);
  root.classList.toggle("html-weakness", state.weak);
  root.style.colorScheme = dark ? "dark" : "light";

  root.style.setProperty("--el-color-primary", state.primary);
  for (let i = 1; i <= 9; i++) {
    root.style.setProperty(
      `--el-color-primary-light-${i}`,
      mixColor(state.primary, dark ? "#141414" : "#ffffff", i / 10)
    );
  }
  root.style.setProperty(
    "--el-color-primary-dark-2",
    mixColor(state.primary, dark ? "#ffffff" : "#000000", 0.2)
  );

  root.style.setProperty("--lr-primary", state.primary);
  root.style.setProperty(
    "--lr-primary-soft",
    `rgb(${r} ${g} ${b} / ${dark ? 20 : 9}%)`
  );
  root.style.setProperty(
    "--lr-primary-strong",
    mixColor(state.primary, dark ? "#ffffff" : "#000000", dark ? 0.18 : 0.16)
  );

  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...state }));
  } catch {
    // 隐私模式下写入失败不影响本次会话
  }
}

let initialized = false;

/** 应用启动时调用一次：接管系统深色监听并应用已存的主题 */
export function setupTheme() {
  if (initialized) return;
  initialized = true;

  watch(() => [state.mode, state.primary, state.grey, state.weak], applyTheme, {
    immediate: true
  });

  media?.addEventListener("change", event => {
    systemDark.value = event.matches;
    if (state.mode === "system") applyTheme();
  });
}

export function useTheme() {
  const isDark = computed(
    () => state.mode === "dark" || (state.mode === "system" && systemDark.value)
  );

  return {
    state,
    isDark,
    presets: THEME_PRESETS,
    setMode: (mode: ThemeMode) => {
      state.mode = mode;
    },
    setPrimary: (primary: string) => {
      state.primary = primary;
    },
    setGrey: (value: boolean) => {
      state.grey = value;
    },
    setWeak: (value: boolean) => {
      state.weak = value;
    },
    resetTheme: () => {
      Object.assign(state, DEFAULT_THEME);
    }
  };
}
