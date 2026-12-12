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
  Wallet
} from "@lucide/vue";
import LrIcon from "./LrIcon.vue";

defineOptions({ name: "LrNavIcon" });

const props = withDefaults(
  defineProps<{ name?: string; size?: number }>(),
  { name: "", size: 16 }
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

const icon = computed<Component | null>(() => MAP[props.name] ?? null);
</script>

<template>
  <component
    :is="icon"
    v-if="icon"
    :size="size"
    :stroke-width="1.9"
    aria-hidden="true"
  />
  <LrIcon v-else :name="name" :size="size" />
</template>
