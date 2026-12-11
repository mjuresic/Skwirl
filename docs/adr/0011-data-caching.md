# ADR-0011 — Data caching: Room forecast cache, schema, freshness and retention

**Status:** Accepted (W-004). **Date:** 2026-12-07

## Context

SPEC §4 establishes Room as the local source of truth for cached forecasts with atomic refreshes. SPEC §5.3 requires:
- caching by place/coordinates and coverage window, storing retrieval and expiry timestamps;
- configurable freshness defaults of 15 minutes for current conditions and 60 minutes for hourly/daily forecasts;
- retaining the last usable forecast during transient network errors while clearly distinguishing stale data from data
  beyond its actual coverage;
- never presenting expired forecast values for times outside actual coverage;
- bounded cache retention;
- Room schema export committed to version control, migration tests for schema evolution, and no destructive migration of
  production data;
- compliance with provider storage terms.

ADR-0008 fixes UTC `Instant`, location `ZoneId`, `LocalDate` for daily summaries, injected `Clock`, and half-open
`[retrievedAt, expiresAt)` freshness semantics. ADR-0009 selects Open-Meteo's free non-commercial API, whose IP-scoped
rate limits make client caching essential.

## Provider storage terms check (read 2026-12-07)

| Claim | Source |
|---|---|
| API weather data is provided under **CC BY 4.0** ("copy and redistribute the material in any medium or format and adapt: remix, transform, and build upon the material") with visible attribution (`https://open-meteo.com/`) and indication of changes | https://open-meteo.com/en/licence |
| Free API terms govern non-commercial usage and IP/application rate limits (600/min, 5,000/h, 10,000/day, 300,000/month) and contain no prohibition on local client-side caching | https://open-meteo.com/en/terms |
| Client caching supports staying well within free-tier rate limits; the non-commercial showcase boundary in ADR-0009 continues to apply | https://open-meteo.com/en/terms, ADR-0009 |

Because cached forecasts can be displayed offline, attribution metadata (`WeatherSource`: id, display name, attribution
URL) is persisted on every snapshot so UI screens always render the required Open-Meteo attribution.

## Decision

1. **Room 2.8.5 via KSP and the Room Gradle plugin (`androidx.room`).**
   - `core/data/build.gradle.kts` configures `room { schemaDirectory("$projectDir/schemas") }` and exports schema
     version 1 to `core/data/schemas/com.mobile.skwirl.core.data.cache.SkwirlWeatherDatabase/1.json`, committed in Git (moved with the package to `…core.data.local.SkwirlWeatherDatabase/` on 2026-12-11).
   - `WeatherCacheModule` builds `SkwirlWeatherDatabase` with `@ApplicationContext` and **no**
     `fallbackToDestructiveMigration*` calls (neither in debug nor release). Future schema versions must supply explicit
     or auto migrations verified against exported schema JSON.

2. **Normalised relational schema (chosen over a single serialized payload column).**
   Four tables model places and forecast series:
   - `cached_places`: canonical `place_key` PK, display fields (`name`, `region`, `country`), `time_zone_id`, exact
     `latitude`/`longitude`, and `last_accessed_at_epoch_ms` (indexed for LRU eviction).
   - `forecast_snapshots`: `place_key` PK + FK → `cached_places` (`ON DELETE CASCADE`), `WeatherSource` attribution
     fields, `retrieved_at_epoch_ms` (indexed for age eviction), `current_expires_at_epoch_ms`,
     `forecast_expires_at_epoch_ms`, nullable `coverage_start_epoch_ms`/`coverage_end_epoch_ms`, and nullable
     `@Embedded(prefix = "current_")` current conditions columns.
   - `hourly_forecasts`: composite PK `(place_key, time_epoch_ms)`, FK → `forecast_snapshots` (`ON DELETE CASCADE`),
     nullable measurement columns.
   - `daily_forecasts`: composite PK `(place_key, date_iso)`, FK → `forecast_snapshots` (`ON DELETE CASCADE`), nullable
     measurement and sunrise/sunset columns.

   Why normalised tables instead of a single JSON blob column:
   - Atomic `@Transaction` replace + `ON DELETE CASCADE` cleanly swaps the snapshot and child rows with SQLite ACID
     guarantees and zero orphan rows.
   - Age and LRU retention eviction execute in SQL without deserializing payloads.
   - Nullable columns map domain `null` values directly to SQL `NULL` (never sentinel `0.0`), and `WeatherCondition`
     round-trips losslessly through `wmo_code: Int?` (`Known` and `Unknown(code)`).
   - Room's exported schema JSON and future `MigrationTestHelper` runs validate real column-level evolution rather than
     hiding format changes inside an opaque string.
   - M2 route-weather features (J-006) can query coverage spans or hourly ranges directly.

   Because Room `@Relation` queries do not emit a guaranteed `ORDER BY`, the read mapper explicitly sorts hourly rows by
   `timeEpochMs` and daily rows by `LocalDate` before constructing `Forecast`.

3. **Canonical `PlaceKey` derivation.**
   - `PlaceKey` rounds `latitude` and `longitude` to 4 decimal places (`0.0001°`, ~11 m at the equator) using
     `BigDecimal` with `RoundingMode.HALF_UP` (locale-independent), normalising `-0.0000` to `0.0000`, and appends
     `|${timeZone.id}` (`"$lat,$lon|${timeZone.id}"`).
   - Including `ZoneId` prevents reusing a snapshot whose daily local-date boundaries were computed for a different time
     zone. Exact coordinates and display fields remain stored on `cached_places`, while reads (`get` and `observe`)
     re-label `CachedForecast.forecast.place` with the **requested** `Place` so rounded-key hits satisfy
     `ForecastSnapshot`'s `forecast.place == place` invariant by default. `PlaceKey` contains coordinates and must never
     be logged (SPEC §4.1).

4. **Time storage (ADR-0008).**
   - All `Instant` values are stored as UTC epoch milliseconds (`INTEGER`). Millisecond resolution preserves exact
     half-open boundary checks (e.g., `14m 59.999s` vs `15m 00.000s`).
   - `DailyForecast.date` is stored as ISO-8601 `YYYY-MM-DD` (`TEXT`), avoiding timezone drift across DST transitions
     (23-hour spring-forward and 25-hour fall-back days).
   - `Place.timeZone` is stored as `ZoneId.id` (`TEXT`).

5. **Atomic replace and reactive reads.**
   - `ForecastCacheDao.replaceForecast` runs in a `@Transaction`: `@Upsert` place (avoiding `REPLACE` delete-cascade
     side effects if future tables reference `cached_places`), `deleteSnapshot` (cascading to hourly and daily rows),
     and insert snapshot + hourly + daily. `RoomForecastCache.replace` wraps `replaceForecast` and
     `ForecastRetentionDao.evictBeyondRetention` inside one `database.withTransaction` block so writes and eviction
     commit atomically.
   - `observe(place)` exposes a `@Transaction` `@Relation` `Flow<CachedForecast?>` on `@IoDispatcher`. Access-recency
     updates (`last_accessed_at_epoch_ms`) are excluded from `distinctUntilChanged` comparisons so LRU touches never
     trigger duplicate emissions.

6. **Read-time coverage filtering and freshness states.**
   - Every read captures `clock.instant()` once and applies coverage filtering, actual-bucket coverage checks, and
     `Forecast.evaluateFreshness` against that single instant (ADR-0008):
     - `hourly` keeps only rows in `[nowBucket, storedCoverage.endInclusive]` (past hours and out-of-coverage rows are
       never served).
     - `daily` keeps only rows with `date >= today` in `place.timeZone`.
     - `current` is cleared (`null`) whenever the domain's actual-bucket check (`Forecast.currentHourForecast`) finds no
       hourly row covering `nowBucket` (past coverage end, before coverage start, interior gap, or empty hourly series).
     - `freshness` and `status` are evaluated on the final returned (filtered) `Forecast` so callers always see
       consistent `forecast`, `freshness`, and `status`.
   - `CacheStatus` explicitly distinguishes:
     - `FRESH`: within expiry and covering `nowBucket`.
     - `STALE`: past 15-minute current or 60-minute forecast expiry (or custom `FreshnessPolicy` override), but still
       within coverage and usable offline.
     - `EXPIRED_COVERAGE`: `freshness.isBeyondCoverage == true` (past coverage end, before coverage start, empty hourly,
       or interior gap at `nowBucket`).

7. **Bounded retention (`CacheRetentionPolicy`).**
   - Configurable defaults: `maxPlaces = 20` (LRU by `last_accessed_at_epoch_ms DESC, place_key ASC`) and `maxAge = 7`
     days (half-open: snapshots with `age >= maxAge`, i.e., `retrievedAt <= now - maxAge`, are evicted).
   - Enforced uniformly across all keys (including the target of `replace`) inside the `replace` transaction and on
     demand via `ForecastCache.evictBeyondRetention(now)`.

8. **Test strategy: JVM in-memory Room with Robolectric 4.18.1.**
   - `RoomForecastCacheTest` runs against `Room.inMemoryDatabaseBuilder` under Robolectric (`sdk = 33`, matching
     `minSdk = 33` and the JDK 17 test toolchain). This keeps Room persistence, foreign-key cascades, concurrent
     transactional replace, DST round-trips, freshness boundaries, and retention eviction inside the fast JVM
     `qualityCheck` gate without needing a booted emulator.
   - When schema version 2 is introduced, migration tests using `MigrationTestHelper` against `core/data/schemas/` will
     be added alongside the migration.

## Alternatives rejected

- **Single serialized JSON payload column:** simpler write path, but opaque to Room schema export and migration checks,
  prevents SQL-level filtering/queries for M2 route checkpoints, and forces full payload decoding during inspection.
- **DataStore (Preferences/Proto) for forecasts:** suitable for small user settings, not relational multi-place hourly
  series with transactional replace and SQL cascade eviction.
- **`fallbackToDestructiveMigration`:** violates SPEC §5.3 and hides migration regressions.
- **Instrumented-only Room tests:** slower feedback loop and excluded from headless JVM `qualityCheck`.

## Consequences / cost

- Normalised entities and mappers add modest boilerplate compared to a JSON blob, repaid in schema safety, cascade
  hygiene, and future M2 queryability.
- `Instant` sub-millisecond nanoseconds are truncated to milliseconds on persistence (Open-Meteo timestamps have
  one-second resolution).
- W-005 (`WeatherRepository`) builds on `ForecastCache` directly (rounded-key hits already re-label `forecast.place` to
  the requested `Place` for `ForecastSnapshot`) and decides whether partial remote payloads (non-empty
  `MappingWarning`s, ADR-0009) replace a more complete cached snapshot.

## Repository policy (W-005)

`OfflineFirstWeatherRepository` reads everything it shows from `ForecastCache`; a fetched forecast reaches the UI only
after `replace`.

- **When it fetches:** once when `observeForecast` is collected and the entry is missing, `STALE` or `EXPIRED_COVERAGE`,
  and on every `refresh`. There is no timer and no automatic retry after a failure. The first emission is the cache as
  found plus that decision, even if the refresh finishes immediately.
- **Success** means the forecast could be read back from the cache after the write. If retention or a concurrent delete
  removed it, the result is `NotFound`.
- **Failures:** the cache is left alone; the snapshot carries `lastError` until the next attempt. An entry removed while
  observed is reported as `NotFound`. Unexpected exceptions become `Unknown` with the class name only. A failure is
  remembered only while the place is observed or held by a 429, so the in-memory status does not grow without bound.
- **Storage exceptions** (read, observe or write) do not end `observeForecast`. They are reported as
  `Unknown("Storage failure: <class>")`; the content already shown is kept, and the cache is subscribed again when the
  next refresh starts or ends, so `refresh` is the way to retry (a call refused by a 429 hold starts none). Each finished
  refresh is numbered, so an observer notices it even if it missed the running state. Cancellation and `Error`s raised
  by the cache end the observation.
- **One request per `PlaceKey`:** concurrent callers share it. It runs in the application scope, so a cancelled collector
  or caller stops waiting without cancelling it, and the result is still cached. It ends on its own because the HTTP
  calls have timeouts and a bounded number (ADR-0009).
- **429 with `Retry-After`:** no request for that place until it elapses (capped at one day); `refresh` returns
  `RateLimited` with the remaining wait. **Without it:** automatic fetches pause for one minute, `refresh` still goes out.
  Holds live in memory and end with the process.
- **Partial forecasts** (non-empty `MappingWarning`s) replace the cached one unless
  - the cached one covers the current hour and the partial one does not, or
  - the cached one is younger than 6 hours and has a series, last hour or last date that the partial one lacks (a partial
    forecast covering the current hour still replaces a cache that does not).

  A discarded response is reported as `Parse`. Series from different retrievals are never merged, and the age limit stops
  a variable the provider no longer sends from freezing the cache.
- **Retention:** `replace` already evicts in its transaction, so the repository does not call `evictBeyondRetention`.

Rejected: merging old series into a new forecast (values would carry the wrong retrieval time); cancelling the request
when the last waiter leaves (reference counting to save at most one small request); a limit across all places (the
provider counts per IP address, so this can be revisited if per-place holds prove too weak).

**Owner decision 2026-12-08:** the repository policy defaults (1-minute pause after a 429 without Retry-After, 1-day cap on
rate-limit holds, 6-hour partial-forecast protection) are approved.
