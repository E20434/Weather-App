import { useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError, fetchWeather } from './lib/api'
import type { WeatherResponse } from './types/weather'

function formatDay(datetime: string): string {
  const date = new Date(`${datetime}T00:00:00`)
  return date.toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' })
}

function formatTime(epochSeconds: number): string {
  return new Date(epochSeconds * 1000).toLocaleTimeString(undefined, {
    hour: 'numeric',
    minute: '2-digit',
  })
}

export default function App() {
  const [location, setLocation] = useState('')
  const [weather, setWeather] = useState<WeatherResponse | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const query = location.trim()
    if (!query) return

    setLoading(true)
    setError(null)
    try {
      const data = await fetchWeather(query)
      setWeather(data)
    } catch (err) {
      setWeather(null)
      setError(err instanceof ApiError ? err.message : 'Something went wrong. Please try again.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="min-h-screen bg-slate-900 text-slate-100">
      <div className="mx-auto flex max-w-2xl flex-col gap-6 px-4 py-10">
        <header className="text-center">
          <h1 className="text-3xl font-bold tracking-tight">Weather</h1>
          <p className="mt-1 text-sm text-slate-400">
            Search any city to see current conditions and a 5-day forecast.
          </p>
        </header>

        <form onSubmit={handleSubmit} className="flex gap-2">
          <input
            type="text"
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            placeholder="e.g. London, Tokyo, New York"
            className="flex-1 rounded-lg border border-slate-700 bg-slate-800 px-4 py-2 text-slate-100 placeholder-slate-500 outline-none focus:border-sky-500"
          />
          <button
            type="submit"
            disabled={loading || !location.trim()}
            className="rounded-lg bg-sky-600 px-5 py-2 font-medium text-white transition hover:bg-sky-500 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {loading ? 'Searching…' : 'Search'}
          </button>
        </form>

        {error && (
          <div className="rounded-lg border border-red-800 bg-red-950/50 px-4 py-3 text-sm text-red-300">
            {error}
          </div>
        )}

        {weather && (
          <div className="flex flex-col gap-6">
            <section className="rounded-xl bg-slate-800 p-6 shadow-lg">
              <h2 className="text-xl font-semibold">{weather.location}</h2>
              {weather.description && (
                <p className="mt-1 text-sm text-slate-400">{weather.description}</p>
              )}

              {weather.currentConditions && (
                <div className="mt-4 flex items-end justify-between">
                  <div>
                    <span className="text-5xl font-light">
                      {Math.round(weather.currentConditions.temp)}°
                    </span>
                    <p className="mt-1 text-slate-300">{weather.currentConditions.conditions}</p>
                  </div>
                  <dl className="grid grid-cols-2 gap-x-6 gap-y-1 text-sm text-slate-400">
                    <dt>Feels like</dt>
                    <dd className="text-right text-slate-200">
                      {Math.round(weather.currentConditions.feelslike)}°
                    </dd>
                    <dt>Humidity</dt>
                    <dd className="text-right text-slate-200">
                      {weather.currentConditions.humidity}%
                    </dd>
                    <dt>Wind</dt>
                    <dd className="text-right text-slate-200">
                      {weather.currentConditions.windspeed} km/h
                    </dd>
                    <dt>As of</dt>
                    <dd className="text-right text-slate-200">
                      {formatTime(weather.currentConditions.datetime)}
                    </dd>
                  </dl>
                </div>
              )}
            </section>

            {weather.days && weather.days.length > 0 && (
              <section className="grid grid-cols-2 gap-3 sm:grid-cols-5">
                {weather.days.slice(0, 5).map((day) => (
                  <div
                    key={day.datetime}
                    className="flex flex-col items-center gap-1 rounded-lg bg-slate-800 p-3 text-center"
                  >
                    <span className="text-xs font-medium text-slate-400">
                      {formatDay(day.datetime)}
                    </span>
                    <span className="text-sm text-slate-300">{day.conditions}</span>
                    <span className="text-sm">
                      <span className="font-semibold">{Math.round(day.tempmax)}°</span>{' '}
                      <span className="text-slate-500">{Math.round(day.tempmin)}°</span>
                    </span>
                  </div>
                ))}
              </section>
            )}
          </div>
        )}
      </div>
    </div>
  )
}
