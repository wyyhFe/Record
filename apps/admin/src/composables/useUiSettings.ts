import { computed } from "vue";
import { useGlobal } from "@pureadmin/utils";
import { useAppStoreHook } from "@/store/modules/app";
import { useMultiTagsStoreHook } from "@/store/modules/multiTags";

export type MenuLayout = "vertical" | "horizontal" | "mix";
export type TagsStyle = "chrome" | "card" | "smart";

/**
 * 界面设置：沿用 pure-admin 的 responsive-storage（$storage）与 tags store，
 * 刷新后依旧生效，不再另起一套存储。
 */
export function useUiSettings() {
  const { $storage } = useGlobal<GlobalPropertiesApi>();
  const appStore = useAppStoreHook();
  const tagsStore = useMultiTagsStoreHook();

  const configure = computed<any>(() => $storage?.configure ?? {});

  function writeConfigure(key: string, value: unknown) {
    $storage.configure = { ...configure.value, [key]: value };
  }

  const menuLayout = computed<MenuLayout>(
    () => (appStore.layout as MenuLayout) || "vertical"
  );
  const showLogo = computed(() => configure.value.showLogo !== false);
  const showTabs = computed(() => configure.value.hideTabs !== true);
  const tagsStyle = computed<TagsStyle>(
    () => (configure.value.tagsStyle as TagsStyle) || "chrome"
  );
  const showFooter = computed(() => configure.value.hideFooter !== true);
  const tabsCache = computed(() => configure.value.multiTagsCache === true);

  function setMenuLayout(value: MenuLayout) {
    appStore.setLayout(value);
    // appStore 只改内存，这里落到 responsive-storage，刷新后由 app store 回读
    $storage.layout = { ...($storage.layout ?? {}), layout: value };
  }

  return {
    configure,
    menuLayout,
    showLogo,
    showTabs,
    tagsStyle,
    showFooter,
    tabsCache,
    setMenuLayout,
    setShowLogo: (value: boolean) => writeConfigure("showLogo", value),
    setShowTabs: (value: boolean) => writeConfigure("hideTabs", !value),
    setTagsStyle: (value: TagsStyle) => writeConfigure("tagsStyle", value),
    setShowFooter: (value: boolean) => writeConfigure("hideFooter", !value),
    setTabsCache: (value: boolean) => {
      writeConfigure("multiTagsCache", value);
      tagsStore.multiTagsCacheChange(value);
    }
  };
}
