<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Check } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrEditorPage from "@/components/lr/LrEditorPage.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  createMemorial,
  getMemorialList,
  updateMemorial
} from "@/api/memorial";
import {
  createAdminMemorial,
  getAdminMemorials,
  updateAdminMemorial
} from "@/api/admin";

defineOptions({ name: "MemorialEditor" });

const route = useRoute();
const router = useRouter();

const adminMode = computed(() => Boolean(route.query.accountId));
const accountId = ref(String(route.query.accountId ?? ""));
const memorialId = computed(() => String(route.query.id ?? ""));
const isEdit = computed(() => Boolean(memorialId.value));
const isUserLayout = computed(() => (route.meta as any)?.layout === "user");

const loading = ref(false);
const saving = ref(false);

const form = reactive({
  title: "",
  type: "ANNIVERSARY",
  memorialDate: dayjs().format("YYYY-MM-DD"),
  annualRepeat: true,
  remark: ""
});

/** 没有单条查询接口，编辑时从列表里按 id 取一条回填 */
async function loadDetail() {
  if (!isEdit.value) return;
  if (adminMode.value && !accountId.value) return;
  loading.value = true;
  try {
    const res = adminMode.value
      ? await getAdminMemorials({
          accountId: accountId.value,
          current: 1,
          size: 100
        })
      : await getMemorialList({ current: 1, size: 100 });
    const list = res.data?.list ?? [];
    const item: any = list.find(row => String(row.id) === memorialId.value);
    if (!item) {
      message("纪念日不存在或已删除", { type: "error" });
      return;
    }
    form.title = item.title ?? "";
    form.type = item.type || "ANNIVERSARY";
    form.memorialDate = item.memorialDate ?? form.memorialDate;
    form.annualRepeat = item.annualRepeat !== false;
    form.remark = item.remark ?? "";
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!form.title.trim() || !form.memorialDate) {
    message("标题和日期都要填", { type: "warning" });
    return;
  }
  if (adminMode.value && !accountId.value) {
    message("请先选择账号", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const payload = {
      title: form.title.trim(),
      type: form.type,
      memorialDate: form.memorialDate,
      annualRepeat: form.annualRepeat,
      remark: form.remark || undefined
    };
    const res =
      adminMode.value && isEdit.value
        ? await updateAdminMemorial(accountId.value, memorialId.value, payload)
        : adminMode.value
          ? await createAdminMemorial(accountId.value, payload)
          : isEdit.value
            ? await updateMemorial(memorialId.value, payload)
            : await createMemorial(payload);
    if (res.code === 0) {
      message(isEdit.value ? "纪念日已更新" : "纪念日已添加", {
        type: "success"
      });
      goBack();
      return;
    }
    message(userFacingError(res.message, "保存失败，请稍后重试"), {
      type: "error"
    });
  } finally {
    saving.value = false;
  }
}

function goBack() {
  router.push(
    adminMode.value
      ? { path: "/memorial/list", query: { accountId: accountId.value } }
      : "/me/memorial"
  );
}

onMounted(loadDetail);
</script>

<template>
  <LrEditorPage
    :title="isEdit ? '编辑纪念日' : '添加纪念日'"
    :user-layout="isUserLayout"
    :loading="loading"
  >
    <template #actions>
      <LrAccountSelect v-if="adminMode" v-model="accountId" />
      <el-button type="primary" :icon="Check" :loading="saving" @click="save">
        保存
      </el-button>
    </template>

    <section class="ed-card">
      <el-form label-position="top">
        <el-form-item label="标题" required>
          <el-input
            v-model="form.title"
            maxlength="60"
            placeholder="例如：我们的相识日"
          />
        </el-form-item>
        <div class="ed-grid">
          <el-form-item label="类型">
            <el-select v-model="form.type" style="width: 100%">
              <el-option label="生日" value="BIRTHDAY" />
              <el-option label="纪念日" value="ANNIVERSARY" />
              <el-option label="节日" value="HOLIDAY" />
              <el-option label="其他" value="OTHER" />
            </el-select>
          </el-form-item>
          <el-form-item label="日期" required>
            <el-date-picker
              v-model="form.memorialDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </div>
        <el-form-item label="每年重复">
          <el-switch v-model="form.annualRepeat" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="3"
            maxlength="200"
            placeholder="想记住的细节"
          />
        </el-form-item>
      </el-form>
    </section>
  </LrEditorPage>
</template>

<style scoped lang="scss">
.ed-card {
  max-width: 640px;
  padding: 20px 22px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: var(--lr-radius);
  box-shadow: var(--lr-shadow);
}

.ed-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
</style>
