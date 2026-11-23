<script setup lang="ts">
/**
 * AuroraBackground —— 参考 Inspira UI 的 aurora-background 组件。
 * 纯 CSS 实现（无依赖），多层径向渐变模糊光斑 + 缓慢漂浮动画。
 * 用法：<AuroraBackground /> 置于容器内 absolute 层，内容置于其上。
 *
 * 尺寸用 % + px 混合（不依赖 vw/vh），使组件在全屏登录页和
 * 320×430 桌面组件窗口里都能正确填充与动画。
 */
withDefaults(
  defineProps<{
    /** 主题：light 用于浅色页，dark 用于深色玻璃卡 */
    theme?: 'light' | 'dark'
  }>(),
  { theme: 'dark' }
)
</script>

<template>
  <div class="aurora" :class="`aurora--${theme}`" aria-hidden="true">
    <span class="aurora-blob aurora-blob--1" />
    <span class="aurora-blob aurora-blob--2" />
    <span class="aurora-blob aurora-blob--3" />
    <span class="aurora-blob aurora-blob--4" />
    <span class="aurora-grain" />
  </div>
</template>

<style scoped>
.aurora {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
  border-radius: inherit;
}

.aurora--dark {
  background:
    radial-gradient(ellipse at 20% 20%, rgb(30 27 75 / 90%), transparent 50%),
    radial-gradient(ellipse at 80% 0%, rgb(49 46 129 / 70%), transparent 55%),
    linear-gradient(135deg, #0f0c29 0%, #1a1a40 45%, #2b1055 100%);
}

.aurora--light {
  background:
    radial-gradient(ellipse at 15% 15%, rgb(79 70 229 / 14%), transparent 55%),
    radial-gradient(ellipse at 85% 10%, rgb(109 93 240 / 12%), transparent 50%),
    radial-gradient(ellipse at 50% 100%, rgb(236 72 153 / 8%), transparent 55%),
    #f7f8fc;
}

.aurora-blob {
  position: absolute;
  display: block;
  border-radius: 50%;
  filter: blur(60px);
  opacity: 0.55;
  will-change: transform;
}

.aurora--dark .aurora-blob {
  opacity: 0.5;
}

.aurora-blob--1 {
  width: 52%;
  height: 52%;
  left: -10%;
  top: -14%;
  background: radial-gradient(circle, #4f46e5 0%, transparent 70%);
  animation: aurora-drift-1 18s ease-in-out infinite alternate;
}

.aurora-blob--2 {
  width: 46%;
  height: 46%;
  right: -8%;
  top: 6%;
  background: radial-gradient(circle, #7c3aed 0%, transparent 70%);
  animation: aurora-drift-2 22s ease-in-out infinite alternate;
}

.aurora-blob--3 {
  width: 40%;
  height: 40%;
  left: 22%;
  bottom: -18%;
  background: radial-gradient(circle, #06b6d4 0%, transparent 70%);
  animation: aurora-drift-3 20s ease-in-out infinite alternate;
}

.aurora-blob--4 {
  width: 34%;
  height: 34%;
  right: 14%;
  bottom: -6%;
  background: radial-gradient(circle, #ec4899 0%, transparent 70%);
  animation: aurora-drift-4 26s ease-in-out infinite alternate;
}

/* 细噪点纹理，避免纯渐变发闷 */
.aurora-grain {
  position: absolute;
  inset: 0;
  opacity: 0.05;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='120' height='120'%3E%3Cfilter id='n'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='3'/%3E%3C/filter%3E%3Crect width='120' height='120' filter='url(%23n)'/%3E%3C/svg%3E");
}

@keyframes aurora-drift-1 {
  from { transform: translate(0, 0) scale(1); }
  to { transform: translate(10%, 8%) scale(1.15); }
}

@keyframes aurora-drift-2 {
  from { transform: translate(0, 0) scale(1.05); }
  to { transform: translate(-9%, 11%) scale(0.95); }
}

@keyframes aurora-drift-3 {
  from { transform: translate(0, 0) scale(0.95); }
  to { transform: translate(8%, -9%) scale(1.1); }
}

@keyframes aurora-drift-4 {
  from { transform: translate(0, 0) scale(1.1); }
  to { transform: translate(-7%, -7%) scale(0.9); }
}
</style>
