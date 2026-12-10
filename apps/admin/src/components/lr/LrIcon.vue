<script setup lang="ts">
import { computed } from "vue";
import type { Component } from "vue";
import {
  Avatar,
  Bell,
  Calendar,
  Checked,
  Compass,
  ChatDotRound,
  Clock,
  Collection,
  Cpu,
  DataLine,
  Delete,
  Document,
  Edit,
  Files,
  HomeFilled,
  Menu as MenuIcon,
  Money,
  Notebook,
  PieChart,
  Plus,
  PriceTag,
  Refresh,
  Search,
  Setting,
  Star,
  Sunny,
  TrendCharts,
  User,
  View,
  Wallet
} from "@element-plus/icons-vue";

defineOptions({ name: "LrIcon" });

const props = withDefaults(
  defineProps<{
    name?: string;
    size?: number | string;
  }>(),
  { name: "ep:document", size: 18 }
);

/** 菜单里统一存 "ep:xxx" / "ep/xxx"，这里映射到本地 Element Plus 图标，避免运行时请求 iconify。 */
const ICONS: Record<string, Component> = {
  "ep:home-filled": HomeFilled,
  "ep:home": HomeFilled,
  "ep:notebook": Notebook,
  "ep:wallet": Wallet,
  "ep:calendar": Calendar,
  "ep:collection": Collection,
  "ep:setting": Setting,
  "ep:menu": MenuIcon,
  "ep:user": User,
  "ep:avatar": Avatar,
  "ep:checked": Checked,
  "ep:delete": Delete,
  "ep:price-tag": PriceTag,
  "ep:bell": Bell,
  "ep:cpu": Cpu,
  "ep:files": Files,
  "ep:sunny": Sunny,
  "ep:data-line": DataLine,
  "ep:trend-charts": TrendCharts,
  "ep:pie-chart": PieChart,
  "ep:document": Document,
  "ep:money": Money,
  "ep:star": Star,
  "ep:clock": Clock,
  "ep:refresh": Refresh,
  "ep:search": Search,
  "ep:plus": Plus,
  "ep:edit": Edit,
  "ep:view": View,
  "ep:chat-search": ChatDotRound,
  "ep:compass": Compass
};

const icon = computed<Component>(() => {
  const raw = (props.name || "").replace("/", ":");
  return ICONS[raw] ?? ICONS[`${raw}:`] ?? Document;
});
</script>

<template>
  <el-icon :size="size">
    <component :is="icon" />
  </el-icon>
</template>
