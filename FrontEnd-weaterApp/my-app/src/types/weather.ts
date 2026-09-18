export interface CurrentConditions {
  temp: number
  feelslike: number
  humidity: number
  windspeed: number
  conditions: string
  icon: string
  datetime: number
}

export interface DayForecast {
  datetime: string
  tempmax: number
  tempmin: number
  temp: number
  humidity: number
  windspeed: number
  conditions: string
  description: string
  icon: string
}

export interface WeatherResponse {
  location: string
  description: string
  currentConditions: CurrentConditions | null
  days: DayForecast[] | null
  timezone: string
}

export interface ApiErrorBody {
  timestamp: string
  status: number
  error: string
  message: string
  path: string
}
