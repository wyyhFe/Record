<script setup lang="ts">
import { computed } from "vue";
import { useAppStoreHook } from "@/store/modules/app";
import { useUiSettings } from "@/composables/useUiSettings";
import AdminSidebar from "../components/lay-sidebar/index.vue";
import AdminTopbar from "../components/lay-navbar/index.vue";
import AdminTopNav from "../components/lay-navbar/LayNavTop.vue";
import AdminTags from "../components/lay-tag/index.vue";
import AppFooter from "../components/lay-footer/index.vue";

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
