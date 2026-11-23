<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { ApiError } from '@/api/request'
import { fetchUserProfile } from '@/api/user'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import type { UserProfile } from '@/types/domain'
import { ElMessage } from 'element-plus'

const router = useRouter()

const profile = ref<UserProfile | null>(null)
const loading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    profile.value = await fetchUserProfile()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

function onSave(): void {
  // 保存为图片：可接 html2canvas 等库，暂以提示占位
  ElMessage('名片已保存')
}

function onShare(): void {
  // 分享给朋友：可接 navigator.share 或生成海报，暂以提示占位
  ElMessage('已复制分享链接')
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'个人名片'" sub="分享名片给朋友，对方扫码即可访问你的公开主页">
      <el-button plain @click="router.back()">返回</el-button>
    </AppPageHead>

    <div class="flex justify-center">
      <!-- 名片卡 -->
      <div class="cardwrap">
        <div class="brand">LIFE RECORD</div>
        <div class="avatar">
          <span class="avatar-fallback">{{ (profile?.nickname || '?').slice(0, 1) }}</span>
        </div>
        <div class="nm">{{ profile?.nickname || '加载中…' }}</div>
        <div class="sl">{{ profile?.signature || '记录生活，收藏时光' }}</div>
        <div class="stats">
          <div class="st">
            <div class="v">{{ profile?.diaryCount ?? 0 }}</div>
            <div class="l">日记</div>
          </div>
          <div class="st">
            <div class="v">—</div>
            <div class="l">获赞</div>
          </div>
          <div class="st">
            <div class="v">—</div>
            <div class="l">粉丝</div>
          </div>
        </div>
        <div class="qr">
          <i v-for="n in 9" :key="n" />
        </div>
      </div>
    </div>

    <!-- 操作 -->
    <div class="mx-auto mt-4 flex max-w-md gap-3">
      <el-button type="primary" @click="onSave">💾 保存名片</el-button>
      <el-button plain @click="onShare">↗ 分享给朋友</el-button>
    </div>
  </div>
</template>

<style scoped>
.cardwrap {
  position: relative;
  width: 380px;
  padding: 26px 24px;
  overflow: hidden;
  color: #fff;
  background: linear-gradient(160deg, #4f46e5, #6d5df0 60%, #8b7cf6);
  border-radius: 26px;
  box-shadow: 0 16px 40px rgb(79 70 229 / 32%);
}

.cardwrap::after {
  content: '';
  position: absolute;
  top: -80px;
  right: -70px;
  width: 220px;
  height: 220px;
  background: rgb(255 255 255 / 10%);
  border-radius: 50%;
}

.brand {
  position: relative;
  z-index: 2;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 2px;
  opacity: 0.75;
}

.avatar {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 76px;
  height: 76px;
  margin-top: 20px;
  background: rgb(255 255 255 / 20%);
  border: 2.5px solid rgb(255 255 255 / 50%);
  border-radius: 50%;
}

.avatar-fallback {
  font-size: 34px;
  font-weight: 800;
  color: #fff;
}

.nm {
  position: relative;
  z-index: 2;
  margin-top: 12px;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.5px;
}

.sl {
  position: relative;
  z-index: 2;
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  opacity: 0.82;
}

.stats {
  position: relative;
  z-index: 2;
  display: flex;
  gap: 26px;
  margin-top: 22px;
}

.st .v {
  font-size: 19px;
  font-weight: 800;
}

.st .l {
  margin-top: 2px;
  font-size: 10px;
  opacity: 0.75;
}

.qr {
  position: absolute;
  right: 22px;
  bottom: 24px;
  z-index: 2;
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 3px;
  width: 74px;
  height: 74px;
  padding: 6px;
  background: #fff;
  border-radius: 12px;
}

.qr i {
  background: #1a1a22;
  border-radius: 1px;
}

.qr i:nth-child(2n) {
  background: #fff;
}
</style>
