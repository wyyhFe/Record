<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'
import { useClipboard } from '@vueuse/core'
import { domToPng } from 'modern-screenshot'
import QRCode from 'qrcode'

import { ApiError } from '@/api/request'
import { fetchUserProfile } from '@/api/user'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import type { UserProfile } from '@/types/domain'
import { ossThumb } from '@/utils/oss'

const profile = ref<UserProfile | null>(null)
const loading = ref(false)
const cardRef = ref<HTMLElement | null>(null)
/** 保存名片：卡片截成 2 倍图后展示在弹层里，长按保存（iOS 不支持 a[download]） */
const posterUrl = ref('')
const showPoster = ref(false)
const qrDataUrl = ref('')
const { copy, copied } = useClipboard({ legacy: true })

/** 名片二维码指向公开主页；后端放行 /users/public/** 后，未登录扫码也能直接打开 */
const shareUrl = computed(() =>
  profile.value?.id ? `${location.origin}/discover/user-profile/${profile.value.id}` : ''
)

async function renderQr(): Promise<void> {
  if (!shareUrl.value) {
    return
  }
  qrDataUrl.value = await QRCode.toDataURL(shareUrl.value, {
    width: 240,
    margin: 1,
    color: { dark: '#1a1a22', light: '#ffffff' }
  })
}

async function load(): Promise<void> {
  loading.value = true
  try {
    profile.value = await fetchUserProfile()
    await renderQr()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onSave(): Promise<void> {
  if (!cardRef.value) {
    return
  }
  try {
    posterUrl.value = await domToPng(cardRef.value, { scale: 2 })
    showPoster.value = true
  } catch {
    showFailToast('图片生成失败，请直接截图保存')
  }
}

async function onShare(): Promise<void> {
  if (!shareUrl.value) {
    return
  }
  if (typeof navigator.share === 'function') {
    try {
      await navigator.share({
        title: `${profile.value?.nickname || '我'}的个人名片`,
        url: shareUrl.value
      })
    } catch {
      // 用户取消分享面板不算错误
    }
    return
  }
  await copy(shareUrl.value)
  if (copied.value) {
    showSuccessToast('链接已复制')
  } else {
    showFailToast('复制失败，请手动复制地址')
  }
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat pb-10">
    <AppNavbar title="个人名片" />

    <div class="mt-3 px-1">
      <!-- 名片卡 -->
      <div ref="cardRef" class="cardwrap">
        <div class="brand">LIFE RECORD</div>
        <div class="avatar">
          <van-image
            round
            width="76"
            height="76"
            :src="ossThumb(profile?.avatarPath, 160) || ''"
            fit="cover"
            class="avatar-img"
          >
            <template #error>
              <span class="avatar-fallback">{{ (profile?.nickname || '?').slice(0, 1) }}</span>
            </template>
          </van-image>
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
          <img v-if="qrDataUrl" :src="qrDataUrl" alt="名片二维码" />
        </div>
      </div>

      <!-- 操作 -->
      <div class="mt-4 flex gap-3">
        <button type="button" class="btn btn--save" @click="onSave">
          <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" />
            <path d="M17 21v-8H7v8M7 3v5h8" />
          </svg>
          保存名片
        </button>
        <button type="button" class="btn btn--share" @click="onShare">
          <svg viewBox="0 0 24 24" stroke-linecap="round" stroke-linejoin="round">
            <circle cx="18" cy="5" r="3" />
            <circle cx="6" cy="12" r="3" />
            <circle cx="18" cy="19" r="3" />
            <path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4" />
          </svg>
          分享给朋友
        </button>
      </div>

      <p class="mt-4 px-2 text-center text-meta leading-relaxed text-ink-3">
        分享名片给朋友，对方扫码即可访问你的公开主页
      </p>
    </div>

    <!-- 存图结果：长按保存（iOS Safari 不支持 a[download]） -->
    <van-popup v-model:show="showPoster" class="poster-popup" closeable>
      <p class="poster-tip">长按图片保存到相册</p>
      <img v-if="posterUrl" :src="posterUrl" alt="名片海报" class="poster-img" />
    </van-popup>
  </div>
</template>

<style scoped>
.cardwrap {
  position: relative;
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

.avatar-img {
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
  width: 74px;
  height: 74px;
  padding: 6px;
  background: #fff;
  border-radius: 12px;
}

.qr img {
  display: block;
  width: 100%;
  height: 100%;
  border-radius: 6px;
}

.poster-popup {
  padding: 16px;
  background: transparent;
}

.poster-tip {
  margin-bottom: 10px;
  font-size: 13px;
  color: #fff;
  text-align: center;
}

.poster-img {
  display: block;
  width: 78vw;
  max-width: 340px;
  border-radius: 16px;
}

.btn {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  gap: 7px;
  height: 50px;
  font-size: 15px;
  font-weight: 700;
  border: none;
  border-radius: 15px;
  cursor: pointer;
}

.btn svg {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.9;
}

.btn--save {
  color: #fff;
  background: var(--color-primary);
  box-shadow: 0 8px 20px rgb(79 70 229 / 28%);
}

.btn--share {
  color: var(--color-ink);
  background: var(--color-surface);
  border: 1px solid var(--color-line);
}
</style>
