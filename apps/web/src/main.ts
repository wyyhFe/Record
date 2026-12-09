import { createPinia } from 'pinia'
import { createApp } from 'vue'
import Vant, { Lazyload } from 'vant'

import App from './App.vue'
import { router } from './router'
import 'vant/lib/index.css'
import './styles/app.css'

createApp(App).use(createPinia()).use(router).use(Vant).use(Lazyload).mount('#app')
