<script setup lang="ts">
/**
 * 邮箱监听配置弹层：QQ 邮箱 + IMAP 授权码。
 * 创建必填授权码；更新留空沿用旧授权码（后端 saveConfig 会先做连通校验）。
 */
import { reactive, ref, watch } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import { saveBillMailConfig, type BillMailConfig } from '@/api/billMail'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'

const props = defineProps<{
  show: boolean
  /** 当前配置；null = 首次配置 */
  config: BillMailConfig | null
}>()

const emit = defineEmits<{
  'update:show': [value: boolean]
  saved: [config: BillMailConfig]
}>()

const saving = ref(false)
const form = reactive({ email: '', authCode: '', enabled: true })

watch(
  () => props.show,
  (visible) => {
    if (!visible) {
      return
    }
    form.email = props.config?.email ?? ''
    form.authCode = ''
    form.enabled = props.config?.enabled ?? true
  }
)

function close(): void {
  emit('update:show', false)
}

function validateBeforeSave(): boolean {
  if (!form.email.trim()) {
    showFailToast('请填写邮箱地址')
    return false
  }
  if (!props.config && !form.authCode.trim()) {
    showFailToast('首次配置请填写授权码')
    return false
  }
  return true
}

async function onSubmit(): Promise<void> {
  if (!validateBeforeSave()) {
    return
  }
  saving.value = true
  try {
    const saved = await saveBillMailConfig({
      email: form.email.trim(),
      authCode: form.authCode.trim() || undefined,
      enabled: form.enabled
    })
    showSuccessToast('已保存')
    emit('saved', saved)
    close()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <van-popup
    :show="show"
    position="bottom"
    round
    close-on-click-overlay
    @update:show="emit('update:show', $event)"
  >
    <div class="px-4 pb-6 pt-5">
      <p class="text-section font-bold text-ink">{{ config ? '编辑邮箱配置' : '绑定 QQ 邮箱' }}</p>

      <div class="mt-2 rounded-large bg-surface-soft px-1 py-2">
        <van-field
          v-model="form.email"
          label="邮箱"
          placeholder="你的 QQ 邮箱地址"
          clearable
        />
        <van-field
          v-model="form.authCode"
          label="授权码"
          type="password"
          :placeholder="config ? '留空沿用已保存的授权码' : 'QQ 邮箱 IMAP 授权码'"
        />
        <van-field label="自动监听">
          <template #input>
            <van-switch v-model="form.enabled" size="22px" />
          </template>
        </van-field>
      </div>

      <p class="mx-1 mt-3 text-meta leading-relaxed text-ink-3">
        QQ 邮箱需先开启 IMAP：网页版邮箱 → 设置 → 账户 → 开启「IMAP/SMTP 服务」并生成授权码，
        授权码填到这里（不是 QQ 密码）。开启后，小米钱包发来的账单邮件会自动出现在导入记录里。
      </p>

      <div class="mt-4 flex gap-3">
        <AppButton variant="ghost" class="flex-1" @click="close">取消</AppButton>
        <AppButton class="flex-[2]" :loading="saving" @click="onSubmit">保存</AppButton>
      </div>
    </div>
  </van-popup>
</template>
