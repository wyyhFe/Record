<script setup lang="ts">
/**
 * 侧栏/页签用图标：菜单数据里的 ep:*（Element Plus 图标名）映射到 lucide 线性图标，
 * 找不到映射时回落 LrIcon，保证后端新增未知图标不会空白。
 */
import { computed, type Component } from "vue";
import {
  Bell,
  CalendarHeart,
  ChartLine,
  CircleCheckBig,
  Clock,
  Coins,
  Compass,
  Cpu,
  Dot,
  Eye,
  FileText,
  Files,
  House,
  LibraryBig,
  MapPin,
  Menu,
  MessageCircle,
  NotebookPen,
  Pencil,
  PieChart,
  Search,
  Settings,
  Sparkles,
  Star,
  Sun,
  Tag,
  Trash2,
  TrendingUp,
  User,
  UserRound,
  Wallet,
  ShieldCheck,
  FolderOpen
} from "@lucide/vue";

defineOptions({ name: "LrNavIcon" });

const props = withDefaults(
  defineProps<{ name?: string; path?: string; size?: number }>(),
  { name: "", path: "", size: 16 }
);

const MAP: Record<string, Component> = {
  "ep:home-filled": House,
  "ep:home": House,
  "ep:sunny": Sun,
  "ep:notebook": NotebookPen,
  "ep:checked": CircleCheckBig,
  "ep:calendar": CalendarHeart,
  "ep:collection": LibraryBig,
  "ep:magic-stick": Sparkles,
  "ep:wallet": Wallet,
  "ep:money": Coins,
  "ep:price-tag": Tag,
  "ep:delete": Trash2,
  "ep:bell": Bell,
  "ep:user": UserRound,
  "ep:avatar": User,
  "ep:menu": Menu,
  "ep:setting": Settings,
  "ep:data-line": ChartLine,
  "ep:trend-charts": TrendingUp,
  "ep:pie-chart": PieChart,
  "ep:document": FileText,
  "ep:files": Files,
  "ep:compass": Compass,
  "ep:location": MapPin,
  "ep:clock": Clock,
  "ep:star": Star,
  "ep:view": Eye,
  "ep:edit": Pencil,
  "ep:search": Search,
  "ep:chat-search": MessageCircle,
  "ep:cpu": Cpu
};

/** 菜单数据缺 icon 时按路径兜底，保证二级菜单也有统一的线性图标。 */
const PATH_RULES: Array<[RegExp, Component]> = [
  [/\/rag(\/|$)/, MessageCircle],
  [/\/diary/, NotebookPen],
  [/\/checkin/, CircleCheckBig],
  [/\/memorial/, CalendarHeart],
  [/\/knowledge/, LibraryBig],
  [/\/ai(\/|$)/, Sparkles],
  [/\/ledger/, Wallet],
  [/\/recycle/, Trash2],
  [/\/reminder/, Bell],
  [/\/tags?/, Tag],
  [/\/role/, ShieldCheck],
  [/\/user/, UserRound],
  [/\/menu/, Menu],
  [/\/config|\/setting/, Settings],
  [/\/footprint/, MapPin],
  [/\/notification/, Bell],
  [/\/ops/, ChartLine],
  [/\/files?|\/documents?/, FolderOpen],
  [/\/dashboard|\/home/, House]
];

const icon = computed<Component>(() => {
  if (MAP[props.name]) return MAP[props.name];
  const hit = PATH_RULES.find(([re]) => re.test(props.path));
  if (hit) return hit[1];
  return Dot;
});
</script>

<template>
  <component :is="icon" :size="size" :stroke-width="1.9" aria-hidden="true" />
</template>
