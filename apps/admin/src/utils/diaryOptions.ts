/**
 * 日记表单的固定选项。
 *
 * 后端把 mood / weather 存成展示文本（心情存 emoji，天气存中文名），
 * 所以这里只维护「界面能选什么」，不做 code 映射。
 * 与 H5 端 `apps/web/src/constants/enums.ts` 的取值保持一致，两端写出的数据才能互认。
 */

export type MoodOption = { value: string; label: string };

export const MOOD_OPTIONS: MoodOption[] = [
  { value: "😀", label: "开心" },
  { value: "😌", label: "平静" },
  { value: "😴", label: "疲惫" },
  { value: "😢", label: "低落" },
  { value: "🤩", label: "兴奋" },
  { value: "😰", label: "焦虑" }
];

export type WeatherOption = { emoji: string; label: string };

export const WEATHER_OPTIONS: WeatherOption[] = [
  { emoji: "☀️", label: "晴" },
  { emoji: "⛅", label: "多云" },
  { emoji: "☁️", label: "阴" },
  { emoji: "🌧️", label: "小雨" },
  { emoji: "⛈️", label: "雷阵雨" },
  { emoji: "🌦️", label: "阵雨" },
  { emoji: "🌈", label: "彩虹" },
  { emoji: "❄️", label: "雪" },
  { emoji: "🌫️", label: "雾" },
  { emoji: "🌪️", label: "大风" }
];

export type VisibilityOption = { value: number; label: string };

export const VISIBILITY_OPTIONS: VisibilityOption[] = [
  { value: 1, label: "仅自己" },
  { value: 2, label: "共享" },
  { value: 3, label: "公开" }
];
