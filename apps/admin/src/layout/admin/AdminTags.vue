<script setup lang="ts">
import { computed } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Close } from "@element-plus/icons-vue";
import { useMultiTagsStoreHook } from "@/store/modules/multiTags";
import { useUiSettings } from "@/composables/useUiSettings";
import { transformI18n } from "@/plugins/i18n";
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
  if (route.path !== tag.path) router.push(tag.path);
}

function closeTag(tag: any) {
  const wasActive = route.path === tag.path;
  tagsStore.handleTags("splice", tag.path);
  if (wasActive) {
    const next = tags.value[tags.value.length - 1];
    router.push(next?.path ?? firstMenuPath("admin") ?? "/dashboard");
  }
}

function titleOf(tag: any): string {
  return transformI18n(tag.meta?.title ?? "");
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
      <span>{{ titleOf(tag) }}</span>
      <el-icon class="lr-tag-close" :size="11" @click.stop="closeTag(tag)">
        <Close />
      </el-icon>
    </div>
  </div>
</template>
