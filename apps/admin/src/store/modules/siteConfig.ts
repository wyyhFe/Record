import { defineStore } from "pinia";
import { ref } from "vue";
import { i18n } from "@/plugins/i18n";
import { getPublicConfig } from "@/api/config";

/** 与后端 AppConfigBootstrap 的种子保持一致，接口不可用时兜底，避免首屏空白 */
const DEFAULTS: Record<string, string> = {
  "site.name": '{"zh-CN":"记录馆","en":"Life Record"}',
  "site.tagline":
    '{"zh-CN":"Life Record · 个人生活记录系统","en":"Life Record · Personal journal"}',
  "site.brandMark": "记",
  "footer.copyright":
    '{"zh-CN":"© {year} {site} · Life Record","en":"© {year} {site} · Life Record"}',
  "footer.icp": "",
  "footer.icpLink": "https://beian.miit.gov.cn/",
  "footer.police": "",
  "explore.welcome": '{"zh-CN":"Hello 👋 我是","en":"Hello 👋 I am"}',
  "explore.title":
    '{"zh-CN":"把日子过成可以回看的样子。","en":"Make every day worth looking back on."}',
  "explore.subtitle":
    '{"zh-CN":"日记、记账、打卡、纪念日与知识库，一处归档，长期可查。记录不是为了证明什么，只是让时间有迹可循。","en":"Diary, ledger, check-in, anniversaries and knowledge base — archived in one place. Not to prove anything, just to leave a trace."}',
  "explore.quote":
    '{"zh-CN":"岁月漫长，然而值得等待。","en":"The years are long, but worth the wait."}',
  "explore.footerMeta":
    '{"zh-CN":"Life Record · 个人生活记录系统","en":"Life Record · Personal journal"}',
  "login.title": '{"zh-CN":"登录记录馆","en":"Sign in to Life Record"}',
  "login.subtitle":
    '{"zh-CN":"登录后继续记录，管理员默认进入管理台。","en":"Continue recording after signing in. Admins land on the console."}',
  "login.hint":
    '{"zh-CN":"没有账号？请先在 H5 注册；管理员账号在系统初始化时创建。","en":"No account yet? Register in the H5 app first."}',
  "login.githubEnabled": "true",
  "login.googleEnabled": "true"
};

const FALLBACK_LOCALE = "zh-CN";

/** vue-i18n 用 zh/en，配置里用 zh-CN/en，这里做一次归一 */
function currentLocale(): string {
  const locale: any = i18n.global.locale;
  const value = typeof locale === "string" ? locale : locale?.value;
  return value === "en" ? "en" : FALLBACK_LOCALE;
}

/** 值为 JSON（i18n 类型）时按语言取值，否则原样返回 */
function resolveValue(raw: string | undefined, fallback: string): string {
  const text = raw ?? fallback;
  if (!text || !text.trimStart().startsWith("{")) return text;
  try {
    const parsed = JSON.parse(text);
    return parsed?.[currentLocale()] ?? parsed?.[FALLBACK_LOCALE] ?? fallback;
  } catch {
    return text;
  }
}

export const useSiteConfigStore = defineStore("site-config", () => {
  const version = ref(0);
  const values = ref<Record<string, string>>({ ...DEFAULTS });
  const loaded = ref(false);

  /** 原始值（后台编辑用，不解析语言） */
  function raw(key: string): string {
    return values.value[key] ?? DEFAULTS[key] ?? "";
  }

  /** 按当前语言取文案，读不到时回退默认值 */
  function pick(key: string, fallback = ""): string {
    return resolveValue(values.value[key], DEFAULTS[key] ?? fallback);
  }

  /** 开关类配置 */
  function bool(key: string, fallback = true): boolean {
    const text = (values.value[key] ?? DEFAULTS[key] ?? "")
      .toString()
      .trim()
      .toLowerCase();
    if (!text) return fallback;
    return !(text === "false" || text === "0" || text === "off");
  }

  /** 支持 {year} / {site} 占位符的文案 */
  function format(key: string, fallback = ""): string {
    return pick(key, fallback)
      .replace(/\{year\}/g, String(new Date().getFullYear()))
      .replace(/\{site\}/g, pick("site.name", "记录馆"));
  }

  let inFlight: Promise<boolean> | null = null;
  let failures = 0;
  let lastFailureAt = 0;

  /** 连续失败后进入退避，避免后端未部署新接口时反复 401 */
  function inBackoff(): boolean {
    return failures >= 3 && Date.now() - lastFailureAt < 5 * 60_000;
  }

  /** 拉取公开配置；版本未变化时不做任何替换，返回是否更新 */
  function fetchConfig(): Promise<boolean> {
    if (inFlight) return inFlight;
    if (inBackoff()) return Promise.resolve(false);
    inFlight = (async () => {
      try {
        const { code, data } = await getPublicConfig();
        if (code !== 0 || !data) return false;
        failures = 0;
        const sameVersion = loaded.value && data.version === version.value;
        if (sameVersion) return false;
        version.value = data.version ?? 0;
        values.value = { ...DEFAULTS, ...(data.values ?? {}) };
        loaded.value = true;
        return true;
      } catch {
        // 接口异常一律沿用默认值，不影响主流程
        failures += 1;
        lastFailureAt = Date.now();
        return false;
      } finally {
        inFlight = null;
      }
    })();
    return inFlight;
  }

  const timer = ref<number | undefined>(undefined);

  function onVisible() {
    if (!document.hidden) fetchConfig();
  }

  /** 30s 轮询 + 切回标签页立即拉一次（无感生效） */
  function startPolling(interval = 30_000) {
    if (timer.value) return;
    timer.value = window.setInterval(() => {
      if (!document.hidden) fetchConfig();
    }, interval);
    document.addEventListener("visibilitychange", onVisible);
    window.addEventListener("focus", onVisible);
  }

  function stopPolling() {
    if (timer.value) {
      window.clearInterval(timer.value);
      timer.value = undefined;
    }
    document.removeEventListener("visibilitychange", onVisible);
    window.removeEventListener("focus", onVisible);
  }

  return {
    version,
    values,
    loaded,
    raw,
    pick,
    bool,
    format,
    load: fetchConfig,
    refreshIfChanged: fetchConfig,
    reload: fetchConfig,
    startPolling,
    stopPolling
  };
});
