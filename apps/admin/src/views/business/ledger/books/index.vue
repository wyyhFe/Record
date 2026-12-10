<script setup lang="ts">
import { reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { Plus } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { formatMoney } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import { getAdminLedgerBooks, createAdminLedgerBook } from "@/api/admin";
import type { LedgerBookVO } from "@/api/ledger";
import { useAdminList } from "@/composables/useAdminList";

defineOptions({ name: "LedgerBooks" });

const router = useRouter();
const { accountId, rows, total, current, size, loading, load, pageChange } =
  useAdminList<LedgerBookVO>(getAdminLedgerBooks);

const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({ name: "", description: "" });

function openCreate() {
  form.name = "";
  form.description = "";
  dialogVisible.value = true;
}

async function save() {
  if (!form.name.trim()) {
    message("请填写账本名称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const { code, message: msg } = await createAdminLedgerBook(
      accountId.value,
      {
        name: form.name.trim(),
        description: form.description || undefined
      }
    );
    if (code === 0) {
      message("账本已创建", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(msg, "创建失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

function viewEntries(book: any) {
  router.push({ path: "/ledger/list", query: { bookId: String(book.id) } });
}
</script>

<template>
  <LrPage
    title="账本管理"
    description="一个账号可以有多个账本；流水必须归属某个账本。"
    accent="var(--lr-ledger)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px"
          >共 {{ total }} 本</span
        >
        <el-button
          v-perms="'ledger:book:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建账本
        </el-button>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="rows">
          <template #empty>
            <LrEmpty
              title="这个账号还没有账本"
              description="先建一本默认账本，再去「记账管理」录入第一笔流水。"
            >
              <template #action>
                <el-button
                  v-perms="'ledger:book:create'"
                  type="primary"
                  @click="openCreate"
                >
                  新建账本
                </el-button>
              </template>
            </LrEmpty>
          </template>
          <el-table-column label="账本名称" min-width="180">
            <template #default="{ row }">
              <span class="lr-strong">{{ row.name }}</span>
            </template>
          </el-table-column>
          <el-table-column label="说明" min-width="260" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="lr-muted">{{ row.description || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="流水条数" width="110" align="right">
            <template #default="{ row }">
              <span class="lr-num lr-strong">{{ row.entryCount ?? 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="本月支出" width="130" align="right">
            <template #default="{ row }">
              <span class="lr-num" style="color: var(--lr-danger)">
                ¥{{ formatMoney(row.monthExpense) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" @click="viewEntries(row)">
                查看流水
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div style="display: flex; justify-content: flex-end; padding: 0 14px">
        <el-pagination
          :current-page="current"
          :page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          background
          @current-change="pageChange"
        />
      </div>
    </section>

    <el-dialog v-model="dialogVisible" title="新建账本" width="420px">
      <el-form label-position="top">
        <el-form-item label="账本名称" required>
          <el-input
            v-model="form.name"
            placeholder="例如：日常开销"
            maxlength="40"
          />
        </el-form-item>
        <el-form-item label="说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="200"
            placeholder="这本账记录什么"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          创建账本
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>
