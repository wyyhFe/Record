import { createPinia } from 'pinia'
import { createApp } from 'vue'

import 'element-plus/theme-chalk/dark/css-vars.css'
// JS API（ElMessage/ElMessageBox）的样式无法被 unplugin-vue-components 按需注入，
// 必须显式引入，否则 toast/确认框以裸文本渲染。
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'

import App from './App.vue'
import { router } from './router'
import './styles/app.css'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.mount('#app')
