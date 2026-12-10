const Layout = () => import("@/layout/index.vue");

export default [
  {
    // 不再提供独立登录页：统一在 C 端右上角弹窗登录
    path: "/login",
    name: "Login",
    redirect: "/explore?login=1",
    meta: {
      title: "登录",
      showLink: false
    }
  } as any,
  // 全屏403（无权访问）页面
  {
    path: "/access-denied",
    name: "AccessDenied",
    component: () => import("@/views/error/403.vue"),
    meta: {
      title: "403",
      showLink: false
    }
  },
  // 全屏500（服务器出错）页面
  {
    path: "/server-error",
    name: "ServerError",
    component: () => import("@/views/error/500.vue"),
    meta: {
      title: "500",
      showLink: false
    }
  },
  {
    path: "/redirect",
    component: Layout,
    meta: {
      title: "加载中",
      showLink: false
    },
    children: [
      {
        path: "/redirect/:path(.*)",
        name: "Redirect",
        component: () => import("@/layout/redirect.vue")
      }
    ]
  },
  {
    path: "/account-settings",
    name: "AccountSettings",
    component: () => import("@/views/account-settings/index.vue"),
    meta: {
      title: "账户设置",
      showLink: false
    }
  },
  // OAuth 回调页面（后端授权成功后重定向到此）
  {
    path: "/auth/callback",
    name: "AuthCallback",
    component: () => import("@/views/auth/callback.vue"),
    meta: {
      title: "OAuth 回调",
      showLink: false
    }
  },
  // 日记编写：独立整页（C 端与管理台共用同一个组件），靠 accountId 查询参数切模式。
  // 挂在 Layout 下才能保留壳层；showLink:false 让它不进菜单与标签条。
  {
    path: "/diary-page",
    component: Layout,
    meta: {
      title: "日记",
      showLink: false
    },
    children: [
      {
        path: "/me/diary/edit",
        name: "MeDiaryEdit",
        component: () => import("@/views/diary-editor/index.vue"),
        meta: {
          title: "写日记",
          showLink: false,
          layout: "user"
        }
      },
      {
        path: "/me/diary/detail/:id",
        name: "MeDiaryDetail",
        component: () => import("@/views/diary-detail/index.vue"),
        meta: {
          title: "日记详情",
          showLink: false,
          layout: "user"
        }
      },
      {
        path: "/diary/edit",
        name: "AdminDiaryEdit",
        component: () => import("@/views/diary-editor/index.vue"),
        meta: {
          title: "写日记",
          showLink: false,
          layout: "admin"
        }
      }
    ]
  },
  // 打卡 / 记账 / 纪念日的编写页：同样整页、同样 C 端与管理台共用
  {
    path: "/entry-page",
    component: Layout,
    meta: {
      title: "编辑",
      showLink: false
    },
    children: [
      {
        path: "/me/checkin/edit",
        name: "MeCheckinEdit",
        component: () => import("@/views/checkin-editor/index.vue"),
        meta: { title: "打卡任务", showLink: false, layout: "user" }
      },
      {
        path: "/checkin/edit",
        name: "AdminCheckinEdit",
        component: () => import("@/views/checkin-editor/index.vue"),
        meta: { title: "打卡任务", showLink: false, layout: "admin" }
      },
      {
        path: "/me/ledger/edit",
        name: "MeLedgerEdit",
        component: () => import("@/views/ledger-editor/index.vue"),
        meta: { title: "记一笔", showLink: false, layout: "user" }
      },
      {
        path: "/ledger/edit",
        name: "AdminLedgerEdit",
        component: () => import("@/views/ledger-editor/index.vue"),
        meta: { title: "记一笔", showLink: false, layout: "admin" }
      },
      {
        path: "/me/memorial/edit",
        name: "MeMemorialEdit",
        component: () => import("@/views/memorial-editor/index.vue"),
        meta: { title: "纪念日", showLink: false, layout: "user" }
      },
      {
        path: "/memorial/edit",
        name: "AdminMemorialEdit",
        component: () => import("@/views/memorial-editor/index.vue"),
        meta: { title: "纪念日", showLink: false, layout: "admin" }
      }
    ]
  },
  // 下面是一个无layout菜单的例子（一个全屏空白页面），因为这种情况极少发生，所以只需要在前端配置即可（配置路径：src/router/modules/remaining.ts）
  {
    path: "/empty",
    name: "Empty",
    component: () => import("@/views/empty/index.vue"),
    meta: {
      title: "空白页",
      showLink: false
    }
  }
] satisfies Array<RouteConfigsTable>;
