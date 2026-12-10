import { onMounted, reactive, ref, watch } from "vue";
import { useUserStoreHook } from "@/store/modules/user";
import { userFacingError } from "@/utils/errors";

type Fetcher = (params: Record<string, any>) => Promise<any>;

/**
 * 管理台列表页通用状态：账号范围 + 筛选 + 分页 + 加载。
 * 约定后端分页参数为 current/size（PageQuery），响应为 { list, total }。
 */
export function useAdminList<T = any>(
  fetcher: Fetcher,
  initialFilters: Record<string, any> = {}
) {
  const userStore = useUserStoreHook();
  const accountId = ref<string>(
    userStore.accountId ? String(userStore.accountId) : ""
  );
  const rows = ref<T[]>([]);
  const total = ref(0);
  const current = ref(1);
  const size = ref(10);
  const loading = ref(false);
  const error = ref("");
  const filters = reactive<Record<string, any>>({ ...initialFilters });

  async function load() {
    if (!accountId.value) {
      rows.value = [];
      total.value = 0;
      return;
    }
    loading.value = true;
    error.value = "";
    try {
      const res = await fetcher({
        accountId: accountId.value,
        current: current.value,
        size: size.value,
        ...filters
      });
      if (res.code === 0) {
        rows.value = res.data?.list ?? res.data ?? [];
        total.value = Number(res.data?.total ?? rows.value.length);
      } else {
        error.value = res.message || "加载失败";
        rows.value = [];
        total.value = 0;
      }
    } catch (e: any) {
      error.value = userFacingError(e?.message, "加载失败，请稍后重试");
      rows.value = [];
      total.value = 0;
    } finally {
      loading.value = false;
    }
  }

  function search() {
    current.value = 1;
    load();
  }

  function reset() {
    Object.keys(filters).forEach(key => {
      filters[key] = initialFilters[key] ?? "";
    });
    search();
  }

  function pageChange(page: number) {
    current.value = page;
    load();
  }

  function sizeChange(pageSize: number) {
    size.value = pageSize;
    current.value = 1;
    load();
  }

  watch(accountId, () => {
    current.value = 1;
    load();
  });

  onMounted(load);

  return {
    accountId,
    rows,
    total,
    current,
    size,
    loading,
    error,
    filters,
    load,
    search,
    reset,
    pageChange,
    sizeChange
  };
}
