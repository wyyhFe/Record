import dayjs from "dayjs";

export function formatDate(value?: string | null): string {
  return value ? dayjs(value).format("YYYY-MM-DD") : "—";
}

export function formatDateTime(value?: string | null): string {
  return value ? dayjs(value).format("YYYY-MM-DD HH:mm") : "—";
}

export function formatMonthDay(value?: string | null): string {
  return value ? dayjs(value).format("MM-DD") : "—";
}

export function formatMoney(value?: number | string | null): string {
  const num = Number(value ?? 0);
  return num.toLocaleString("zh-CN", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  });
}

const VISIBILITY_LABELS: Record<number, string> = {
  1: "仅自己",
  2: "共享",
  3: "公开"
};

export function visibilityLabel(value?: number | string): string {
  const code = Number(value);
  return VISIBILITY_LABELS[code] ?? "—";
}

export const MOOD_LABELS: Record<string, string> = {
  HAPPY: "开心",
  CALM: "平静",
  TIRED: "疲惫",
  SAD: "低落",
  EXCITED: "兴奋",
  ANXIOUS: "焦虑"
};

export function moodLabel(value?: string): string {
  if (!value) return "—";
  return MOOD_LABELS[value] ?? value;
}

const RESOURCE_LABELS: Record<number, string> = {
  1: "日记",
  2: "记账流水"
};

export function resourceLabel(value?: number | string): string {
  const code = Number(value);
  return RESOURCE_LABELS[code] ?? "—";
}

export function daysUntil(date?: string): number | null {
  if (!date) return null;
  const target = dayjs(date).startOf("day");
  return target.diff(dayjs().startOf("day"), "day");
}

/** 生日/纪念日下一次到来的日期（每年重复时）。 */
export function nextOccurrence(
  date?: string,
  annualRepeat?: boolean
): string | null {
  if (!date) return null;
  if (!annualRepeat) return date;
  const original = dayjs(date);
  const now = dayjs().startOf("day");
  let next = original.year(now.year());
  if (next.isBefore(now, "day")) {
    next = next.add(1, "year");
  }
  return next.format("YYYY-MM-DD");
}
