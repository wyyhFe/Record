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
  createLedgerEntry,
  getLedgerBookList,
  getLedgerEntryList,
  updateLedgerEntry,
  type LedgerBookVO
} from "@/api/ledger";
import {
  createAdminLedgerEntry,
  getAdminLedgerBooks,
  getAdminLedgerEntries,
  updateAdminLedgerEntry
} from "@/api/admin";
import { getTagList, type TagVO } from "@/api/tags";
import { getAdminTags } from "@/api/admin";

defineOptions({ name: "LedgerEditor" });

const route = useRoute();
const router = useRouter();

const adminMode = computed(() => Boolean(route.query.accountId));
const accountId = ref(String(route.query.accountId ?? ""));
const entryId = computed(() => String(route.query.id ?? ""));
const isEdit = computed(() => Boolean(entryId.value));
const isUserLayout = computed(() => (route.meta as any)?.layout === "user");

const loading = ref(false);
const saving = ref(false);
const books = ref<LedgerBookVO[]>([]);
const tags = ref<TagVO[]>([]);

const form = reactive({
  bookId: "" as string | number,
  type: 2 as 1 | 2,
  amount: 0,
  entryDate: dayjs().format("YYYY-MM-DD"),
  remark: "",
  tagIds: [] as Array<number | string>
});

async function loadContext() {
  try {
    if (adminMode.value) {
      if (!accountId.value) return;
      const [bookRes, tagRes] = await Promise.all([
        getAdminLedgerBooks({
          accountId: accountId.value,
          current: 1,
          size: 100
        }),
        getAdminTags({ accountId: accountId.value, moduleType: 2 })
      ]);
      if (bookRes.code === 0) books.value = bookRes.data?.list ?? [];
      if (tagRes.code === 0) tags.value = tagRes.data ?? [];
    } else {
      const [bookRes, tagRes] = await Promise.all([
        getLedgerBookList({ current: 1, size: 100 }),
        getTagList({ moduleType: 2 })
      ]);
      if (bookRes.code === 0) books.value = bookRes.data?.list ?? [];
      if (tagRes.code === 0) tags.value = tagRes.data ?? [];
    }
    // 新建时默认选第一个账本，省一次点击；带 bookId 进来（从账本页跳）则优先用它
    if (!form.bookId) {
      const preferred = String(route.query.bookId ?? "");
      const hit = books.value.find(book => String(book.id) === preferred);
      form.bookId = hit?.id ?? books.value[0]?.id ?? "";
    }
  } catch {
    books.value = [];
    tags.value = [];
  }
}

/** 没有单条查询接口，编辑时从列表里按 id 取一条回填 */
async function loadDetail() {
  if (!isEdit.value || !entryId.value) return;
  if (adminMode.value && !accountId.value) return;
  loading.value = true;
  try {
    const res = adminMode.value
      ? await getAdminLedgerEntries({
          accountId: accountId.value,
          current: 1,
          size: 100,
          // 后端按年必传；不传 month 即整年，编辑回填才不会被月份筛掉
          year: dayjs().year()
        })
      : await getLedgerEntryList({ current: 1, size: 100 });
    const list = res.data?.list ?? [];
    const entry: any = list.find(item => String(item.id) === entryId.value);
    if (!entry) {
      message("流水不存在或已删除", { type: "error" });
      return;
    }
    form.bookId = entry.bookId ?? "";
    form.type = Number(entry.type) === 1 ? 1 : 2;
    form.amount = Number(entry.amount);
    form.entryDate = entry.entryDate;
    form.remark = entry.remark ?? "";
    form.tagIds = (entry.tagIds ?? []).map(id => id);
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!form.bookId) {
    message("请选择账本", { type: "warning" });
    return;
  }
  if (!form.amount || Number(form.amount) <= 0) {
    message("金额需要大于 0", { type: "warning" });
    return;
  }
  if (adminMode.value && !accountId.value) {
    message("请先选择账号", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const payload = {
      bookId: form.bookId,
      type: form.type,
      amount: Number(form.amount),
      entryDate: form.entryDate,
      remark: form.remark || undefined,
      tagIds: form.tagIds
    };
    const res =
      adminMode.value && isEdit.value
        ? await updateAdminLedgerEntry(accountId.value, entryId.value, payload)
        : adminMode.value
          ? await createAdminLedgerEntry(accountId.value, payload)
          : isEdit.value
            ? await updateLedgerEntry(entryId.value, payload)
            : await createLedgerEntry(payload);
    if (res.code === 0) {
      message(isEdit.value ? "流水已更新" : "流水已创建", { type: "success" });
      goBack();
      return;
    }
    message(userFacingError(res.message, "保存失败，请检查填写内容后重试"), {
      type: "error"
    });
  } finally {
    saving.value = false;
  }
}

function goBack() {
  router.push(
    adminMode.value
      ? { path: "/ledger/list", query: { accountId: accountId.value } }
      : "/me/ledger"
  );
}

onMounted(async () => {
  await Promise.all([loadContext(), loadDetail()]);
});
</script>

<template>
  <LrEditorPage
    :title="isEdit ? '编辑流水' : '记一笔'"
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
        <el-form-item label="类型">
          <el-radio-group v-model="form.type">
            <el-radio-button :value="2">支出</el-radio-button>
            <el-radio-button :value="1">收入</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <div class="ed-grid">
          <el-form-item label="金额" required>
            <el-input-number
              v-model="form.amount"
              :min="0"
              :precision="2"
              :step="1"
              controls-position="right"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="日期">
            <el-date-picker
              v-model="form.entryDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </div>
        <el-form-item label="账本">
          <el-select
            v-model="form.bookId"
            placeholder="选择账本"
            style="width: 100%"
          >
            <el-option
              v-for="book in books"
              :key="book.id"
              :label="book.name"
              :value="book.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="标签">
          <el-select
            v-model="form.tagIds"
            multiple
            collapse-tags
            placeholder="选择标签"
            style="width: 100%"
          >
            <el-option
              v-for="tag in tags"
              :key="tag.id"
              :label="tag.name"
              :value="tag.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="3"
            maxlength="200"
            placeholder="这笔钱花在哪"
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
