import { message } from "@/utils/message";
import { getDiaryList, deleteDiary } from "@/api/diary";
import { reactive, ref, onMounted } from "vue";
import type { PaginationProps } from "@pureadmin/table";
import {
  createColumns,
  formatDateTime,
  formatDate,
  renderMoodTag,
  renderTags,
  renderImagePreview
} from "@/utils/table";

export function useDiary() {
  const form = reactive({
    recordDate: "",
    mood: "",
    content: ""
  });

  const dataList = ref([]);
  const loading = ref(true);
  const selectedIds = ref<number[]>([]);

  const pagination = reactive<PaginationProps>({
    total: 0,
    pageSize: 10,
    currentPage: 1,
    background: true
  });

  const columns: TableColumnList = createColumns({
    selectable: true,
    showId: true,
    extra: [
      {
        label: "记录日期",
        prop: "recordDate",
        width: 120,
        formatter: ({ recordDate }) => formatDate(recordDate)
      },
      {
        label: "内容",
        prop: "content",
        minWidth: 200,
        showOverflowTooltip: true
      },
      {
        label: "心情",
        prop: "mood",
        width: 100,
        cellRenderer: ({ row }) => renderMoodTag(row.mood)
      },
      {
        label: "标签",
        prop: "tags",
        minWidth: 150,
        cellRenderer: ({ row }) => renderTags(row.tags)
      },
      {
        label: "图片",
        prop: "imageUrls",
        width: 100,
        cellRenderer: ({ row }) => renderImagePreview(row.imageUrls)
      },
      {
        label: "创建时间",
        prop: "createdAt",
        width: 160,
        formatter: ({ createdAt }) => formatDateTime(createdAt)
      }
    ],
    operation: true
  });

  function handleSizeChange(val: number) {
    pagination.pageSize = val;
    onSearch();
  }

  function handleCurrentChange(val: number) {
    pagination.currentPage = val;
    onSearch();
  }

  function handleSelectionChange(val) {
    selectedIds.value = val.map(item => item.id);
  }

  async function onSearch() {
    loading.value = true;
    const { code, data } = await getDiaryList({
      pageNum: pagination.currentPage,
      pageSize: pagination.pageSize,
      ...form
    });
    if (code === 0) {
      dataList.value = data.list || [];
      pagination.total = data.total;
    }
    setTimeout(() => {
      loading.value = false;
    }, 300);
  }

  const resetForm = formEl => {
    if (!formEl) return;
    formEl.resetFields();
    onSearch();
  };

  async function handleDelete(row) {
    const { code } = await deleteDiary(row.id);
    if (code === 0) {
      message("删除日记成功", { type: "success" });
      onSearch();
    }
  }

  async function handleBatchDelete() {
    if (!selectedIds.value.length) {
      message("请选择要删除的日记", { type: "warning" });
      return;
    }
    for (const id of selectedIds.value) {
      await deleteDiary(id);
    }
    message(`批量删除${selectedIds.value.length}条日记成功`, {
      type: "success"
    });
    selectedIds.value = [];
    onSearch();
  }

  onMounted(() => {
    onSearch();
  });

  return {
    form,
    loading,
    columns,
    dataList,
    pagination,
    selectedIds,
    onSearch,
    resetForm,
    handleDelete,
    handleBatchDelete,
    handleSizeChange,
    handleCurrentChange,
    handleSelectionChange
  };
}
