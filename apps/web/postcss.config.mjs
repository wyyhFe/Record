import tailwindcss from '@tailwindcss/postcss'
import mobile from 'postcss-mobile-forever'

export default {
  plugins: [
    tailwindcss(),
    mobile({
      // 设计稿基于 375px 宽度编码；Vant 4 本身也是 375 基准，统一处理
      viewportWidth: 375,
      // 应用最外层选择器：用于大屏/桌面端居中
      appSelector: '#app',
      // 伸缩视图最大宽度：达到后不再等比放大（H5 在桌面/宽屏上保持手机观感，居中展示）
      maxDisplayWidth: 580,
      // 移动端竖屏：px -> vw
      mobileUnit: 'vw',
      // 保留 1px 边框线（避免被换算成 0.267vw 后在某些设备上消失）
      valueBlackList: ['1px'],
      // 圆角/阴影等视觉量级小，保留整数 px 精度
      unitPrecision: 3
    })
  ]
}
