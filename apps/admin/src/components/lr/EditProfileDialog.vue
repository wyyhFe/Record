<script setup lang="ts">
import { computed, reactive, ref, watch } from "vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { useUserStoreHook } from "@/store/modules/user";
import { getProfile, updateProfile } from "@/api/profile";

defineOptions({ name: "EditProfileDialog" });

const props = defineProps<{ modelValue: boolean }>();
const emit = defineEmits<{
  (e: "update:modelValue", value: boolean): void;
  (e: "saved"): void;
}>();

const userStore = useUserStoreHook();

const visible = computed({
  get: () => props.modelValue,
  set: value => emit("update:modelValue", value)
});

const form = reactive({
  nickname: "",
  birthday: "",
  gender: 0 as number,
  signature: ""
});
const loading = ref(false);
const saving = ref(false);

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getProfile();
    if (code === 0 && data) {
      form.nickname = data.nickname ?? "";
      form.birthday = data.birthday ?? "";
      form.gender = Number(data.gender ?? 0);
      form.signature = data.signature ?? "";
    }
  } finally {
    loading.value = false;
  }
}

async function save() {
  if (!form.nickname.trim()) {
    message("请输入昵称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const {
      code,
      data,
      message: msg
    } = await updateProfile({
      nickname: form.nickname.trim(),
      birthday: form.birthday || undefined,
      gender: form.gender,
      signature: form.signature.trim() || undefined
    });
    if (code === 0) {
      if (data?.nickname) userStore.SET_NICKNAME(data.nickname);
      message("资料已更新", { type: "success" });
      emit("saved");
      visible.value = false;
    } else {
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

watch(
  () => props.modelValue,
  value => {
    if (value) load();
  }
);
</script>

<template>
  <el-dialog
    v-model="visible"
    title="编辑资料"
    width="460px"
    align-center
    append-to-body
    class="edit-profile-dialog"
  >
    <div v-loading="loading">
      <el-form label-position="top">
        <el-form-item label="昵称">
          <el-input v-model="form.nickname" maxlength="30" />
        </el-form-item>
        <el-form-item label="签名">
          <el-input
            v-model="form.signature"
            maxlength="80"
            placeholder="一句话介绍自己"
          />
        </el-form-item>
        <div class="edit-profile-row">
          <el-form-item label="生日">
            <el-date-picker
              v-model="form.birthday"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择生日"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="性别">
            <el-select v-model="form.gender" style="width: 100%">
              <el-option label="未设置" :value="0" />
              <el-option label="男" :value="1" />
              <el-option label="女" :value="2" />
            </el-select>
          </el-form-item>
        </div>
      </el-form>
    </div>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="save">
        保存
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped lang="scss">
.edit-profile-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
</style>
