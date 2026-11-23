/**
 * 外部免费 API 封装（前端直连，无 key，支持 CORS）
 * - 每日短句：一言 hitokoto (https://v1.hitokoto.cn)
 * - 天气：Open-Meteo (https://open-meteo.com)
 */

// ==================== 每日短句（一言） ====================

export interface DailyQuote {
  /** 短句内容 */
  text: string
  /** 出处（如"《活着》"） */
  from: string
  /** 作者 */
  author: string
}

/**
 * 获取每日短句
 * @param categories 分类（默认 d=文学、e=诗词）
 */
export async function fetchDailyQuote(
  categories: string[] = ['d', 'e']
): Promise<DailyQuote> {
  const params = new URLSearchParams({
    c: categories.join('&c='),
    encode: 'json'
  })
  
  const response = await fetch(`https://v1.hitokoto.cn/?${params}`)
  if (!response.ok) {
    throw new Error(`一言 API 请求失败（HTTP ${response.status}）`)
  }
  
  const data = await response.json()
  return {
    text: data.hitokoto || '',
    from: data.from || '',
    author: data.from_who || ''
  }
}

// ==================== 天气（Open-Meteo） ====================

export interface WeatherData {
  /** 温度（℃） */
  temperature: number
  /** 天气描述（中文） */
  description: string
  /** 天气 emoji */
  emoji: string
  /** 风速（km/h） */
  windSpeed: number
  /** 城市（可选，需逆地理编码） */
  city?: string
}

/** WMO 天气代码 → 中文描述 + emoji */
const WEATHER_CODES: Record<number, { description: string; emoji: string }> = {
  0: { description: '晴', emoji: '☀️' },
  1: { description: '基本晴', emoji: '🌤️' },
  2: { description: '多云', emoji: '⛅' },
  3: { description: '阴', emoji: '☁️' },
  45: { description: '雾', emoji: '🌫️' },
  48: { description: '雾凇', emoji: '🌫️' },
  51: { description: '毛毛雨', emoji: '🌦️' },
  53: { description: '小雨', emoji: '🌧️' },
  55: { description: '中雨', emoji: '🌧️' },
  61: { description: '小雨', emoji: '🌧️' },
  63: { description: '中雨', emoji: '🌧️' },
  65: { description: '大雨', emoji: '🌧️' },
  71: { description: '小雪', emoji: '❄️' },
  73: { description: '中雪', emoji: '❄️' },
  75: { description: '大雪', emoji: '❄️' },
  77: { description: '雪粒', emoji: '🌨️' },
  80: { description: '阵雨', emoji: '🌦️' },
  81: { description: '中阵雨', emoji: '🌦️' },
  82: { description: '强阵雨', emoji: '⛈️' },
  85: { description: '阵雪', emoji: '🌨️' },
  86: { description: '中阵雪', emoji: '🌨️' },
  95: { description: '雷阵雨', emoji: '⛈️' },
  96: { description: '雷阵雨+冰雹', emoji: '⛈️' },
  99: { description: '强雷暴', emoji: '⛈️' }
}

/**
 * 获取当前天气
 * @param latitude 纬度
 * @param longitude 经度
 */
export async function fetchCurrentWeather(
  latitude: number,
  longitude: number
): Promise<WeatherData> {
  const params = new URLSearchParams({
    latitude: latitude.toString(),
    longitude: longitude.toString(),
    current_weather: 'true',
    timezone: 'auto'
  })
  
  const response = await fetch(`https://api.open-meteo.com/v1/forecast?${params}`)
  if (!response.ok) {
    throw new Error(`Open-Meteo 请求失败（HTTP ${response.status}）`)
  }
  
  const data = await response.json()
  const weather = data.current_weather
  const code = weather.weathercode

  return {
    temperature: Math.round(weather.temperature),
    description: WEATHER_CODES[code]?.description || '未知',
    emoji: WEATHER_CODES[code]?.emoji || '❓',
    windSpeed: Math.round(weather.windspeed)
  }
}
