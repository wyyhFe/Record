<script setup lang="ts">
import { computed } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Close } from "@element-plus/icons-vue";
import LrNavIcon from "@/components/lr/LrNavIcon.vue";
import { useMultiTagsStoreHook } from "@/store/modules/multiTags";
import { useUiSettings } from "@/composables/useUiSettings";
import { firstMenuPath } from "@/utils/menu";

defineOptions({ name: "AdminTags" });

const route = useRoute();
const router = useRouter();
const tagsStore = useMultiTagsStoreHook();
const { tagsStyle } = useUiSettings();

const tags = computed<any[]>(() =>
  (tagsStore.multiTags ?? []).filter(
    (tag: any) => tag?.meta?.title && tag?.meta?.layout !== "user"
  )
);

function activate(tag: any) {
  // 「首页」页签（根路径 / welcome）固定落到仪表盘，不走 / 的默认重定向
  const isHome = tag.path === "/" || tag.path === "/welcome";
  const target = isHome ? "/dashboard" : tag.path;
  if (route.path !== target) router.push(target);
}

function closeTag(tag: any) {
  if (tag?.meta?.fixedTag) return;
  const wasActive = route.path === tag.path;
  tagsStore.handleTags("splice", tag.path);
  if (wasActive) {
    const next = tags.value[tags.value.length - 1];
    router.push(next?.path ?? firstMenuPath("admin") ?? "/dashboard");
  }
}

function titleOf(tag: any): string {
  return tag.meta?.title ?? "";
}
</script>

<template>
  <div v-if="tags.length > 1" class="lr-tags" :class="`is-style-${tagsStyle}`">
    <div
      v-for="tag in tags"
      :key="tag.path"
      class="lr-tag"
      :class="{ 'is-active': route.path === tag.path }"
      @click="activate(tag)"
    >
      <LrNavIcon
        v-if="tag.meta?.icon"
        :name="tag.meta.icon"
        :size="13"
        class="lr-tag-icon"
      />
      <span>{{ titleOf(tag) }}</span>
      <el-icon
        v-if="!tag.meta?.fixedTag"
        class="lr-tag-close"
        :size="11"
        @click.stop="closeTag(tag)"
      >
        <Close />
      </el-icon>
    </div>
  </div>
</template>

<style scoped>
.lr-tag-icon {
  opacity: 0.72;
}

.lr-tag.is-active .lr-tag-icon {
  opacity: 0.95;
}
</style>
