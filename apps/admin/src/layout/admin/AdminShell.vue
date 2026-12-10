<script setup lang="ts">
import { computed } from "vue";
import { useAppStoreHook } from "@/store/modules/app";
import { useUiSettings } from "@/composables/useUiSettings";
import AdminSidebar from "./AdminSidebar.vue";
import AdminTopbar from "./AdminTopbar.vue";
import AdminTopNav from "./AdminTopNav.vue";
import AdminTags from "./AdminTags.vue";
import AppFooter from "@/layout/shared/AppFooter.vue";

defineOptions({ name: "AdminShell" });

const appStore = useAppStoreHook();
const { menuLayout, showLogo, showTabs, showFooter } = useUiSettings();

const collapsed = computed(() => !appStore.sidebar.opened);
const showSidebar = computed(() => menuLayout.value !== "horizontal");
</script>

<template>
  <div
    class="app-admin lr-shell"
    :class="[{ 'is-collapsed': collapsed }, `is-layout-${menuLayout}`]"
  >
    <AdminSidebar
      v-if="showSidebar"
      :collapsed="collapsed"
      :show-logo="showLogo"
    />
    <div class="lr-main">
      <AdminTopbar
        :collapsed="collapsed"
        :show-collapse="showSidebar"
        @toggle="appStore.toggleSideBar()"
      />
      <AdminTopNav v-if="menuLayout !== 'vertical'" />
      <AdminTags v-if="showTabs" />
      <main class="lr-content">
        <slot />
      </main>
      <AppFooter v-if="showFooter" />
    </div>
  </div>
</template>
