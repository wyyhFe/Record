import { h, defineComponent } from "vue";
import {
  Icon as IconifyIcon,
  addIcon,
  type IconifyIcon as IconifyIconData
} from "@iconify/vue/dist/offline";

// Iconify Icon在Vue里本地使用（用于内网环境）
export default defineComponent({
  name: "IconifyIconOffline",
  components: { IconifyIcon },
  props: {
    icon: {
      default: null
    }
  },
  render() {
    // @iconify/vue 4.3 收紧了 addIcon 的入参类型（name: string, data: IconifyIcon）；
    // 此处 icon 是内联图标数据对象，沿用原有调用形态，显式断言绕过类型收窄。
    if (typeof this.icon === "object")
      addIcon(this.icon as unknown as string, this.icon as IconifyIconData);
    const attrs = this.$attrs;
    if (typeof this.icon === "string") {
      return h(
        IconifyIcon,
        {
          icon: this.icon,
          "aria-hidden": false,
          style: attrs?.style
            ? Object.assign(attrs.style, { outline: "none" })
            : { outline: "none" },
          ...attrs
        },
        {
          default: () => []
        }
      );
    } else {
      return h(
        this.icon,
        {
          "aria-hidden": false,
          style: attrs?.style
            ? Object.assign(attrs.style, { outline: "none" })
            : { outline: "none" },
          ...attrs
        },
        {
          default: () => []
        }
      );
    }
  }
});
