# Weather API — Architecture & Technology Reference

A Spring Boot REST API that fetches current conditions and a multi-day forecast
from the Visual Crossing Weather API, caches responses in Redis, and rate-limits
clients per IP address.

> Scope note: the sibling `FrontEnd-weaterApp/my-app` directory in this repo is
> an untouched Vite + React scaffold (default template code only) — there is no
> frontend integration to document yet.

## 1. Technology Stack

| Concern              | Technology                          | Notes |
|-----------------------|--------------------------------------|-------|
| Language / runtime    | Java 17                              | `pom.xml` `<java.version>` |
| Framework             | Spring Boot 3.2.1                    | via `spring-boot-starter-parent` |
| Web layer             | Spring MVC (`spring-boot-starter-web`) | Synchronous, servlet-based controllers |
| Outbound HTTP client  | Spring WebFlux `WebClient` (`spring-boot-starter-webflux`) | Used in blocking mode (see §4.4) |
| Caching               | Spring Cache abstraction + Redis (`spring-boot-starter-data-redis`, `spring-boot-starter-cache`) | `@Cacheable` on the service layer |
| Rate limiting         | Bucket4j 7.6.0 (token bucket algorithm) | In-memory, per-instance |
| Validation            | Jakarta Bean Validation (`spring-boot-starter-validation`) | `@NotBlank` on path variables |
| Boilerplate reduction | Lombok                               | `@Data`, `@Builder`, `@RequiredArgsConstructor`, `@Slf4j`, `@Getter` |
| Build tool            | Maven                                | `spring-boot-maven-plugin` produces an executable jar |
| Serialization         | Jackson (via Spring Boot defaults)    | JSON in/out, `GenericJackson2JsonRedisSerializer` for cache entries |

## 2. Package Structure

```
com.example.weatherapi
├── WeatherApiApplication      # @SpringBootApplication + @EnableCaching entry point
├── config/
│   ├── RedisConfig            # Custom CacheManager bean (TTL, serializers)
│   ├── WebClientConfig        # WebClient bean pointed at Visual Crossing, with timeout
│   └── WebMvcConfig           # Registers RateLimitInterceptor on /api/weather/**
├── controller/
│   └── WeatherController      # REST endpoints
├── service/
│   └── WeatherService         # Calls external API, maps response, cache boundary
├── interceptor/
│   └── RateLimitInterceptor   # Per-IP token bucket, runs before controller methods
├── dto/
│   ├── VisualCrossingResponse # Maps the external API's JSON shape
│   ├── WeatherResponse        # Public response shape returned to clients
│   └── ErrorResponse          # Uniform error body
└── exception/
    ├── WeatherApiException          # Carries an HttpStatus, thrown by the service
    ├── RateLimitExceededException   # Thrown by the interceptor
    └── GlobalExceptionHandler       # @RestControllerAdvice, maps exceptions → HTTP responses
```

This is a straightforward **layered architecture** (controller → service → external
client), with cross-cutting concerns (rate limiting, exception handling, caching)
factored out rather than embedded in the request path.

## 3. Request Flow

```
Client
  │
  │ GET /api/weather/{location}
  ▼
RateLimitInterceptor.preHandle()          ← cross-cutting: runs before the controller
  │  - resolves a Bucket4j bucket keyed by client IP
  │  - tryConsume(1) succeeds → continue
  │  - fails → throws RateLimitExceededException (caught by GlobalExceptionHandler → 429)
  ▼
WeatherController.getWeather(location)
  │  - @NotBlank validated via @Validated (ConstraintViolationException → 400 if it fails)
  ▼
WeatherService.getWeather(location)        ← @Cacheable(value="weather", key=lowercased location)
  │
  ├─ Cache HIT (Redis) ─────────────────────────► return cached WeatherResponse
  │
  └─ Cache MISS
       │
       ▼
     WebClient → Visual Crossing Weather API (blocking .block() call)
       │
       ├─ success → map VisualCrossingResponse → WeatherResponse → cache it → return
       │
       └─ failure → mapped to WeatherApiException with a specific HttpStatus:
                     400 (bad location), 401 (bad API key), 503 (upstream error),
                     500 (anything else) → GlobalExceptionHandler → JSON ErrorResponse
```

## 4. Key Design Patterns & Decisions

### 4.1 Cache-aside via `@Cacheable`
`WeatherService.getWeather` is annotated `@Cacheable(value = "weather", key =
"#location.toLowerCase()")`. Spring's proxy intercepts the call, checks Redis
first, and only executes the method body (the external API call) on a miss.
Lower-casing the key means `"London"` and `"london"` share one cache entry.
TTL and (de)serialization are configured in `RedisConfig`, **not** via
`application.properties` — a custom `CacheManager` bean fully overrides
Spring Boot's property-based cache autoconfiguration, so `spring.cache.redis.*`
properties would silently have no effect if added back.

### 4.2 DTO / mapping pattern (anti-corruption layer)
`VisualCrossingResponse` mirrors the third-party API's JSON exactly (including
its field names and nesting) and is never returned to clients. `WeatherService`
explicitly maps it to `WeatherResponse`, the API's own public contract. This
means a change in the upstream provider's schema is isolated to the mapping
method (`mapToWeatherResponse` / `mapDay`) instead of leaking into the public
API shape — a classic anti-corruption layer between an external integration
and your own domain model.

### 4.3 Centralized exception handling
`GlobalExceptionHandler` (`@RestControllerAdvice`) is the single place that
turns exceptions into HTTP responses, keeping the controller and service free
of try/catch-to-response boilerplate. Each domain exception
(`WeatherApiException`, `RateLimitExceededException`) already knows the status
it should map to; the handler just formats it into a consistent `ErrorResponse`
body (timestamp, status, error, message, path). A catch-all `Exception` handler
guarantees clients never see a raw stack trace or a non-JSON error page.

### 4.4 Reactive client used synchronously
`WebClient` (from the reactive/WebFlux stack) is used here in a traditional
blocking Spring MVC app, and `.block()` is called immediately after
`bodyToMono(...)`. This is a deliberate, common pragmatic choice — `WebClient`
has a nicer fluent API and built-in timeout support (`WebClientConfig`) than
`RestTemplate`, even without adopting a fully reactive stack. The trade-off:
each request ties up a servlet thread for the duration of the upstream call,
so this does not get WebFlux's non-blocking scalability benefits.

### 4.5 Token bucket rate limiting (per-instance)
`RateLimitInterceptor` keeps one Bucket4j `Bucket` per client IP in a
`ConcurrentHashMap`, refilled per `rate.limit.*` properties (default: 100
requests/hour, refilled continuously). This runs as a Spring MVC
`HandlerInterceptor` registered only on `/api/weather/**` (see
`WebMvcConfig`), so `/api/weather/health` is also covered but nothing outside
that path prefix is.

**Known limitation:** the bucket map is in-memory and per-JVM. If this service
is ever scaled horizontally (multiple instances behind a load balancer), each
instance enforces its own independent limit — a client could get up to
`instances × capacity` requests before being throttled anywhere. Redis is
already a dependency in this project; a distributed bucket (e.g. Bucket4j's
Redis-backed proxy manager) would be the natural upgrade if that matters.

### 4.6 Builder pattern via Lombok
`WeatherResponse`, its nested types, and `ErrorResponse` use `@Builder` for
readable, self-documenting object construction (`WeatherResponse.builder()
.location(...).description(...).build()`), avoiding long constructor
parameter lists or setter chains.

### 4.7 Constructor injection
Every Spring-managed bean uses `@RequiredArgsConstructor` on `final` fields
instead of field injection (`@Autowired` on fields) — dependencies are
explicit, immutable after construction, and trivially mockable in tests.

## 5. Configuration Reference (`application.properties`)

| Property | Purpose | Default |
|---|---|---|
| `server.port` | HTTP port | 8080 |
| `weather.api.url` | Visual Crossing base URL | (hardcoded to VC's timeline endpoint) |
| `weather.api.key` | Visual Crossing API key | **required**, from `WEATHER_API_KEY` env var, no default (fails fast if unset) |
| `weather.api.timeout` | WebClient response timeout (ms) | 5000 |
| `spring.data.redis.host` / `.port` / `.password` | Redis connection | `localhost` / `6379` / empty, overridable via `REDIS_HOST`/`REDIS_PORT`/`REDIS_PASSWORD` |
| `rate.limit.capacity` | Bucket size (max burst) | 100 |
| `rate.limit.refill.tokens` / `.duration` | Refill rate | 100 tokens / 3600s |

## 6. Endpoints

| Method | Path | Description | Rate limited |
|---|---|---|---|
| GET | `/api/weather/{location}` | Current conditions + forecast days for a location string | yes |
| GET | `/api/weather/health` | Liveness check, returns plain text | yes |

## 7. Running Locally

```bash
export WEATHER_API_KEY=your_visual_crossing_key
# optional: REDIS_HOST, REDIS_PORT, REDIS_PASSWORD if Redis isn't on localhost:6379
mvn spring-boot:run
```

A local Redis instance is required — the app has no in-memory cache fallback;
if Redis is unreachable, cache reads/writes will fail.

## 8. Suggested Next Steps (not implemented, out of scope for this pass)

- No automated tests exist yet despite `spring-boot-starter-test` being a
  dependency — worth adding unit tests for `WeatherService`'s mapping logic
  and exception paths, and a `WebMvcTest` for the controller/interceptor.
- If horizontal scaling is ever needed, move rate limiting to a
  Redis-backed Bucket4j proxy manager (see §4.5).
- CORS is not configured; if `FrontEnd-weaterApp` is built out to call this
  API from a browser on a different origin, a CORS policy will need to be
  added to `WebMvcConfig`.
