<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import { Plus } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrPage from "@/components/lr/LrPage.vue";
import LrTable from "@/components/lr/LrTable.vue";
import LrDeleteButton from "@/components/lr/LrDeleteButton.vue";
import {
  createArticleCategory,
  deleteArticleCategory,
  getArticleCategories,
  updateArticleCategory,
  type ArticleCategoryVO
} from "@/api/article";

defineOptions({ name: "ArticleCategoryManage" });

const rows = ref<ArticleCategoryVO[]>([]);
const loading = ref(false);

const dialogVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string,
  name: "",
  sortOrder: 0,
  status: 1
});

async function load(): Promise<void> {
  loading.value = true;
  try {
    const res = await getArticleCategories();
    rows.value = res.data ?? [];
  } finally {
    loading.value = false;
  }
}

function openCreate(): void {
  isEdit.value = false;
  form.id = "";
  form.name = "";
  form.sortOrder = rows.value.length + 1;
  form.status = 1;
  dialogVisible.value = true;
}

function openEdit(row: any): void {
  isEdit.value = true;
  form.id = row.id;
  form.name = row.name;
  form.sortOrder = row.sortOrder ?? 0;
  form.status = row.status ?? 1;
  dialogVisible.value = true;
}

async function save(): Promise<void> {
  if (!form.name.trim()) {
    message("请填写分类名", { type: "warning" });
    return;
  }
  saving.value = true;
  const payload = {
    name: form.name.trim(),
    sortOrder: form.sortOrder,
    status: form.status
  };
  try {
    const res = isEdit.value
      ? await updateArticleCategory(form.id, payload)
      : await createArticleCategory(payload);
    if (res.code === 0) {
      message(isEdit.value ? "分类已更新" : "分类已创建", { type: "success" });
      dialogVisible.value = false;
      void load();
    } else {
      message(userFacingError(res.message, "保存失败，请检查填写内容"), {
        type: "error"
      });
    }
  } finally {
    saving.value = false;
  }
}

async function remove(row: any): Promise<void> {
  const { code, message: msg } = await deleteArticleCategory(row.id);
  if (code === 0) {
    message("分类已删除", { type: "success" });
    void load();
  } else {
    message(userFacingError(msg, "删除失败（分类下有文章时不可删）"), {
      type: "error"
    });
  }
}

onMounted(load);
</script>

<template>
  <LrPage>
    <LrTable
      :data="rows"
      :loading="loading"
      row-key="id"
      empty-title="还没有分类"
      empty-description="文章分类用，排序小的在前。"
    >
      <template #toolbar>
        <span class="lr-muted lr-num">共 {{ rows.length }} 个分类</span>
        <span class="lr-toolbar-spacer" />
        <el-button type="primary" :icon="Plus" @click="openCreate">
          新建分类
        </el-button>
      </template>

      <el-table-column label="名称" min-width="180">
        <template #default="{ row }">
          <span class="category-name">{{ row.name }}</span>
        </template>
      </el-table-column>

      <el-table-column
        label="排序"
        prop="sortOrder"
        width="90"
        align="center"
      />

      <el-table-column label="状态" width="100" align="center">
        <template #default="{ row }">
          <el-tag v-if="row.status === 1" type="success" effect="light"
            >启用</el-tag
          >
          <el-tag v-else type="info" effect="plain">停用</el-tag>
        </template>
      </el-table-column>

      <el-table-column label="操作" width="130" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
          <LrDeleteButton title="删除这个分类？" @confirm="remove(row)" />
        </template>
      </el-table-column>
    </LrTable>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑分类' : '新建分类'"
      width="440px"
    >
      <el-form label-position="top">
        <el-form-item label="分类名" required>
          <el-input
            v-model="form.name"
            maxlength="64"
            placeholder="例如：技术"
          />
        </el-form-item>
        <el-form-item label="排序（小在前）">
          <el-input-number v-model="form.sortOrder" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch
            :model-value="form.status === 1"
            active-text="启用"
            inactive-text="停用"
            @update:model-value="(v: boolean) => (form.status = v ? 1 : 0)"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "创建分类" }}
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>

<style scoped lang="scss">
.category-name {
  font-weight: 600;
}
</style>
