import { ref } from 'vue'

import { fetchCurrentWeather, fetchDailyQuote } from '@/api/external'
import type { DailyQuote, WeatherData } from '@/api/external'

/**
 * 每日短句 + 天气（首页外链卡用）
 *
 * 两者独立加载、互不阻塞：短句失败不影响天气，天气失败不影响短句。
 * 天气需要经纬度，由调用方在浏览器定位成功后传入。
 */
export function useDailyInfo() {
  const quote = ref<DailyQuote | null>(null)
  const weather = ref<WeatherData | null>(null)
  const loading = ref(false)

  async function load(latitude?: number, longitude?: number): Promise<void> {
    loading.value = true
    try {
      const tasks: Promise<void>[] = [
        fetchDailyQuote()
          .then((data) => {
            quote.value = data
          })
          .catch(() => {
            // 短句失败不阻塞天气
          })
      ]

      if (latitude !== undefined && longitude !== undefined) {
        tasks.push(
          fetchCurrentWeather(latitude, longitude)
            .then((data) => {
              weather.value = data
            })
            .catch(() => {
              // 天气失败不阻塞短句
            })
        )
      }

      await Promise.all(tasks)
    } finally {
      loading.value = false
    }
  }

  return { quote, weather, loading, load }
}
