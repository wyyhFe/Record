<script setup lang="ts">
import { computed, watch } from "vue";
import type { FootprintCityFacet, FootprintContentType } from "@/api/footprint";
import type { PlaceStreak, TimePreset } from "../useFootprint";

defineOptions({ name: "FootprintFilters" });

const props = defineProps<{
  provinces: string[];
  cities: FootprintCityFacet[];
  placeMode: boolean;
}>();

const emit = defineEmits<{
  (event: "reset"): void;
}>();

/** 筛选条件用 v-model 各自下发给页面，页面统一持有状态 */
const preset = defineModel<TimePreset>("preset", { required: true });
const range = defineModel<[string, string] | null>("range", { required: true });
const province = defineModel<string>("province", { required: true });
const city = defineModel<string>("city", { required: true });
const contentType = defineModel<FootprintContentType>("contentType", {
  required: true
});
const streak = defineModel<PlaceStreak>("streak", { required: true });

/** 选省份后只留该省的城市；省份清空则全部 */
const cityOptions = computed(() => {
  const selected = province.value;
  return selected
    ? props.cities.filter(item => item.province === selected)
    : props.cities;
});

// 省市是级联的：换了省份后，原来的城市可能已不在选项里
watch(province, () => {
  if (city.value && !cityOptions.value.some(item => item.name === city.value)) {
    city.value = "";
  }
});

function onPresetChange(value: TimePreset): void {
  preset.value = value;
  if (value !== "custom") {
    range.value = null;
  }
}

function onRangeChange(value: [string, string] | null): void {
  range.value = value;
}
</script>

<template>
  <div class="fp-filters">
    <el-select
      :model-value="preset"
      size="small"
      style="width: 108px"
      @update:model-value="onPresetChange"
    >
      <el-option label="全部时间" value="all" />
      <el-option label="今年" value="thisYear" />
      <el-option label="去年" value="lastYear" />
      <el-option label="自定义" value="custom" />
    </el-select>

    <el-date-picker
      v-if="preset === 'custom'"
      :model-value="range"
      type="daterange"
      size="small"
      value-format="YYYY-MM-DD"
      start-placeholder="开始日期"
      end-placeholder="结束日期"
      range-separator="至"
      style="width: 240px"
      @update:model-value="onRangeChange"
    />

    <el-select
      v-model="province"
      placeholder="省份"
      size="small"
      clearable
      style="width: 130px"
    >
      <el-option
        v-for="item in provinces"
        :key="item"
        :label="item"
        :value="item"
      />
    </el-select>

    <el-select
      v-model="city"
      placeholder="城市"
      size="small"
      clearable
      filterable
      style="width: 130px"
    >
      <el-option
        v-for="item in cityOptions"
        :key="item.name"
        :label="`${item.name}（${item.count}）`"
        :value="item.name"
      />
    </el-select>

    <el-select v-model="contentType" size="small" style="width: 112px">
      <el-option label="全部内容" value="ALL" />
      <el-option label="有图片" value="IMAGE" />
      <el-option label="有视频" value="VIDEO" />
    </el-select>

    <el-select
      v-if="placeMode"
      v-model="streak"
      size="small"
      style="width: 120px"
    >
      <el-option label="全部地点" value="all" />
      <el-option label="只去过一次" value="once" />
      <el-option label="去过多次" value="multi" />
      <el-option label="常去地点" value="frequent" />
    </el-select>

    <span class="fp-filters__spacer" />
    <el-button link type="primary" size="small" @click="emit('reset')">
      重置筛选
    </el-button>
  </div>
</template>

<style scoped lang="scss">
.fp-filters {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  padding: 12px 14px;
}

.fp-filters__spacer {
  flex: 1;
}
</style>
