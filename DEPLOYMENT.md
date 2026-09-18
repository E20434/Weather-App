# Deployment Guide (Free Tier: Render + Upstash)

This repo has two deployable services:

- **`weather-API`** — Spring Boot backend, deployed as a Render **Web Service**
  (Docker), needs a Redis instance.
- **`FrontEnd-weaterApp/my-app`** — Vite + React frontend, deployed as a Render
  **Static Site** (no Docker needed — Render builds it directly, and static
  sites don't spin down, unlike free web services).

Redis is hosted separately on **Upstash** (free serverless Redis), since
Render no longer offers a free managed Redis tier.

Nothing here costs money as long as you stay within each provider's free
tier limits (see [Free tier limits](#free-tier-limits) at the bottom).

## Prerequisites

- This repo pushed to GitHub.
- A [Render](https://render.com) account (GitHub sign-in is fine).
- An [Upstash](https://upstash.com) account.
- A [Visual Crossing](https://www.visualcrossing.com/weather-api) API key
  (free tier available) — this is `WEATHER_API_KEY`.

## 1. Create the Redis database (Upstash)

1. Upstash dashboard → **Create Database**.
2. Type: **Redis**, pick any region close to where you'll deploy Render
   (closer region = lower cache latency).
3. Once created, open the database and copy from the **Details** tab:
   - **Endpoint** (host) — e.g. `usw1-xxxx.upstash.io`
   - **Port** — usually `6379` for the TLS port shown alongside the endpoint
   - **Password**
4. Upstash Redis requires TLS — that's why `weather-API` has
   `spring.data.redis.ssl.enabled` wired up to `REDIS_SSL_ENABLED`.

## 2. Deploy the backend (Render Web Service)

1. Render dashboard → **New** → **Web Service** → connect this GitHub repo.
2. **Root Directory**: `weather-API`
3. **Runtime**: Docker (Render will detect the `Dockerfile` automatically).
4. **Instance Type**: Free.
5. **Health Check Path**: `/api/weather/health`
6. **Environment Variables**:

   | Key | Value |
   |---|---|
   | `WEATHER_API_KEY` | your Visual Crossing key |
   | `REDIS_HOST` | Upstash endpoint |
   | `REDIS_PORT` | Upstash port |
   | `REDIS_PASSWORD` | Upstash password |
   | `REDIS_SSL_ENABLED` | `true` |
   | `CORS_ALLOWED_ORIGINS` | leave as `http://localhost:5173` for now — you'll update this after step 3 |

7. Create the service. Render builds the Docker image and deploys it. Note
   the resulting URL, e.g. `https://weather-api-xxxx.onrender.com` — you'll
   need it in the next step.
8. Sanity check: `curl https://weather-api-xxxx.onrender.com/api/weather/health`

## 3. Deploy the frontend (Render Static Site)

Vite bakes `VITE_API_BASE_URL` into the JS bundle **at build time**, so it
must be set before Render runs the build — there's no way to change it at
container runtime for a static site.

1. Render dashboard → **New** → **Static Site** → same GitHub repo.
2. **Root Directory**: `FrontEnd-weaterApp/my-app`
3. **Build Command**: `npm install && npm run build`
4. **Publish Directory**: `dist`
5. **Environment Variables**:

   | Key | Value |
   |---|---|
   | `VITE_API_BASE_URL` | the backend URL from step 2, e.g. `https://weather-api-xxxx.onrender.com` |

6. Create the site. Note its URL, e.g. `https://weather-app-xxxx.onrender.com`.

## 4. Close the CORS loop

Go back to the backend Web Service (step 2) → **Environment** → update
`CORS_ALLOWED_ORIGINS` to the frontend's Render URL from step 3 (comma-
separate multiple origins if needed) → save, which triggers a redeploy.

At this point the deployed frontend can call the deployed backend, which
reads/writes the deployed Redis cache. Open the frontend URL and search a
city to confirm end-to-end.

## 5. CI/CD

### Continuous Integration
`.github/workflows/backend-ci.yml` and `.github/workflows/frontend-ci.yml`
run on every push/PR touching each service: Maven build for the backend
(including a Docker image build), and lint + type-check + build for the
frontend. Treat a red CI run as a merge blocker.

### Continuous Deployment
Render auto-deploys by default whenever you push to the branch each service
is connected to (`main`) — this is your CD, no extra setup required. That
also means a broken commit on `main` gets deployed immediately once CI
passes on GitHub's side, since the two aren't currently linked.

If you'd rather have Render deploy *only* after CI passes, do this instead:

1. In each Render service → **Settings** → **Build & Deploy** → turn **Auto-
   Deploy** off.
2. **Settings** → **Deploy Hook** → copy the hook URL.
3. Add it as a repo secret (`RENDER_BACKEND_DEPLOY_HOOK`,
   `RENDER_FRONTEND_DEPLOY_HOOK`).
4. Append a deploy step to the corresponding CI workflow, gated to `main`:

   ```yaml
   - name: Trigger Render deploy
     if: github.ref == 'refs/heads/main' && github.event_name == 'push'
     run: curl -X POST "${{ secrets.RENDER_BACKEND_DEPLOY_HOOK }}"
   ```

   (Use `RENDER_FRONTEND_DEPLOY_HOOK` in `frontend-ci.yml`.)

## Free tier limits

- **Render free Web Service**: spins down after ~15 minutes of no traffic;
  the next request wakes it up with a 30-60s cold start. 750 free instance-
  hours/month shared across your free services.
- **Render free Static Site**: always on, no cold start, no sleep — this is
  why the frontend is deployed as a static site rather than Dockerized.
- **Upstash free Redis**: capped daily command count (check current limits
  in the Upstash dashboard) — comfortably enough for personal/low-traffic
  use, not for real production load.
