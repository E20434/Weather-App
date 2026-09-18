import type { ApiErrorBody, WeatherResponse } from '../types/weather'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

export class ApiError extends Error {
  readonly status: number

  constructor(message: string, status: number) {
    super(message)
    this.status = status
  }
}

export async function fetchWeather(location: string): Promise<WeatherResponse> {
  const response = await fetch(
    `${API_BASE_URL}/api/weather/${encodeURIComponent(location)}`,
  )

  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as ApiErrorBody | null
    throw new ApiError(
      body?.message ?? `Request failed with status ${response.status}`,
      response.status,
    )
  }

  return (await response.json()) as WeatherResponse
}
