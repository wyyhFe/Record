// 根路径落点按登录态 / 角色 / 排版偏好动态决定；/explore 为免登录的 C 端发现页。
import { defaultEntryPath } from "@/utils/menu";

const Layout = () => import("@/layout/index.vue");

export default {
  path: "/",
  name: "Home",
  component: Layout,
  redirect: () => defaultEntryPath(),
  meta: {
    icon: "ep/home-filled",
    title: "首页",
    rank: 0
  } as any,
  children: [
    {
      path: "/explore",
      name: "Explore",
      component: () => import("@/views/explore/index.vue"),
      meta: {
        title: "发现",
        showLink: false,
        layout: "user",
        public: true
      } as any
    },
    {
      path: "/dashboard",
      name: "Dashboard",
      component: () => import("@/views/dashboard/index.vue"),
      meta: {
        title: "仪表盘",
        showLink: true,
        layout: "admin",
        roles: ["admin", "editor"]
      } as any
    }
  ]
} as any;
