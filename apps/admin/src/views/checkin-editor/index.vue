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
  createCheckinTask,
  getCheckinTaskList,
  updateCheckinTask
} from "@/api/checkin";
import {
  createAdminCheckinTask,
  getAdminCheckinTasks,
  updateAdminCheckinTask
} from "@/api/admin";

defineOptions({ name: "CheckinEditor" });

const route = useRoute();
const router = useRouter();

const adminMode = computed(() => Boolean(route.query.accountId));
const accountId = ref(String(route.query.accountId ?? ""));
const taskId = computed(() => String(route.query.id ?? ""));
const isEdit = computed(() => Boolean(taskId.value));
const isUserLayout = computed(() => (route.meta as any)?.layout === "user");

const loading = ref(false);
const saving = ref(false);

const form = reactive({
  name: "",
  description: "",
  startDate: dayjs().format("YYYY-MM-DD")
});

/** 没有单条查询接口，编辑时从列表里按 id 取一条回填 */
async function loadDetail() {
  if (!isEdit.value) return;
  if (adminMode.value && !accountId.value) return;
  loading.value = true;
  try {
    const res = adminMode.value
      ? await getAdminCheckinTasks({
          accountId: accountId.value,
          current: 1,
          size: 100
        })
      : await getCheckinTaskList({ current: 1, size: 100 });
    const list = res.data?.list ?? [];
    const task: any = list.find(
      (item: any) => String(item.id) === taskId.value
    );
    if (!task) {
      message("打卡任务不存在或已删除", { type: "error" });
      return;
    }
    form.name = task.name ?? "";
    form.description = task.description ?? "";
    form.startDate = task.startDate ?? form.startDate;
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!form.name.trim()) {
    message("请填写任务名称", { type: "warning" });
    return;
  }
  if (adminMode.value && !accountId.value) {
    message("请先选择账号", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const payload = {
      name: form.name.trim(),
      description: form.description || undefined,
      startDate: form.startDate || undefined
    };
    const res =
      adminMode.value && isEdit.value
        ? await updateAdminCheckinTask(accountId.value, taskId.value, payload)
        : adminMode.value
          ? await createAdminCheckinTask(accountId.value, payload)
          : isEdit.value
            ? await updateCheckinTask(taskId.value, payload)
            : await createCheckinTask(payload);
    if (res.code === 0) {
      message(isEdit.value ? "任务已更新" : "任务已创建", { type: "success" });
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
      ? { path: "/checkin/list", query: { accountId: accountId.value } }
      : "/me/checkin"
  );
}

onMounted(loadDetail);
</script>

<template>
  <LrEditorPage
    :title="isEdit ? '编辑打卡任务' : '新建打卡任务'"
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
        <el-form-item label="任务名称" required>
          <el-input
            v-model="form.name"
            maxlength="40"
            placeholder="例如：早睡早起"
          />
        </el-form-item>
        <el-form-item label="任务说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="200"
            placeholder="这个任务要做到什么"
          />
        </el-form-item>
        <el-form-item label="开始日期">
          <el-date-picker
            v-model="form.startDate"
            type="date"
            value-format="YYYY-MM-DD"
            style="width: 220px"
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
</style>
