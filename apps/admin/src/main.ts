import App from "./App.vue";
import router from "./router";
import { setupStore } from "@/store";
import { useI18n, transformI18n } from "@/plugins/i18n";
import { getPlatformConfig } from "./config";
import { MotionPlugin } from "@vueuse/motion";
import { useEcharts } from "@/plugins/echarts";
import { createApp, watch, type Directive } from "vue";
import { useVxeTable } from "@/plugins/vxeTable";
import { useElementPlus } from "@/plugins/elementPlus";
import { injectResponsiveStorage } from "@/utils/responsive";
import { setupTheme } from "@/composables/useTheme";
import { useSiteConfigStore } from "@/store/modules/siteConfig";

import Table from "@pureadmin/table";
import PureDescriptions from "@pureadmin/descriptions";

// 引入重置样式
import "./style/reset.scss";
// 导入公共样式
import "./style/index.scss";
// 一定要在main.ts中导入tailwind.css，防止vite每次hmr都会请求src/style/index.scss整体css文件导致热更新慢的问题
import "./style/tailwind.css";
import "element-plus/dist/index.css";
// 双形态设计系统（必须晚于 element-plus 默认样式，保证覆盖生效）
import "./style/design.scss";
// 导入字体图标
import "./assets/iconfont/iconfont.js";
import "./assets/iconfont/iconfont.css";

const app = createApp(App);

// 主题模式 / 主题色在挂载前落到 <html>，避免首屏闪白
setupTheme();

// 自定义指令
import * as directives from "@/directives";
Object.keys(directives).forEach(key => {
  app.directive(key, (directives as { [key: string]: Directive })[key]);
});

// 全局注册@iconify/vue图标库
import {
  IconifyIconOffline,
  IconifyIconOnline,
  FontIcon
} from "./components/ReIcon";
app.component("IconifyIconOffline", IconifyIconOffline);
app.component("IconifyIconOnline", IconifyIconOnline);
app.component("FontIcon", FontIcon);

// 全局注册按钮级别权限组件
import { Auth } from "@/components/ReAuth";
import { Perms } from "@/components/RePerms";
app.component("Auth", Auth);
app.component("Perms", Perms);

// 全局注册vue-tippy
import "tippy.js/dist/tippy.css";
import "tippy.js/themes/light.css";
import VueTippy from "vue-tippy";
app.use(VueTippy);

getPlatformConfig(app).then(async config => {
  setupStore(app);
  // 站点文案（页脚/站点名/发现页/登录提示）在挂载前拉一次，接口失败走内置默认值
  const siteConfig = useSiteConfigStore();
  await siteConfig.load();
  app.use(router);
  await router.isReady();
  router.afterEach(() => siteConfig.refreshIfChanged());
  siteConfig.startPolling();
  // 站点名被后台改掉时（含轮询无感更新），浏览器标题同步变化
  watch(
    () => siteConfig.pick("site.name"),
    () => {
      const pageTitle = transformI18n(router.currentRoute.value.meta?.title);
      const siteName = siteConfig.pick("site.name");
      if (pageTitle && siteName) document.title = `${pageTitle} | ${siteName}`;
    }
  );
  injectResponsiveStorage(app, config);
  app
    .use(MotionPlugin)
    .use(useI18n)
    .use(useElementPlus)
    .use(Table)
    .use(useVxeTable)
    .use(PureDescriptions)
    .use(useEcharts);
  app.mount("#app");
});
