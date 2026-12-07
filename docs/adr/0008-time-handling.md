# ADR-0008 — Time handling, time zones, DST and staleness

**Status:** Accepted (W-001). **Date:** 2026-12-07

## Context
Skwirl shows forecasts for arbitrary places around the world and matches route checkpoints to hourly forecasts by
departure/arrival time (SPEC §3, §5.1, §5.3, §6.2). Using device local time or bare `LocalDateTime` values breaks across
time zones, drops or duplicates hours on DST transitions (23-hour spring-forward and 25-hour fall-back days), and makes
time-dependent logic non-deterministic in tests.

`minSdk = 33` (ADR-0001) provides full native `java.time` without core library desugaring.

## Decision

1. **UTC `Instant` for storage, comparison, expiry and route matching.**
   All point-in-time timestamps in domain models (`Forecast.retrievedAt`, `Forecast.currentExpiresAt`,
   `Forecast.forecastExpiresAt`, `CurrentConditions.validAt`, `HourlyForecast.time`, `DailyForecast.sunrise`,
   `DailyForecast.sunset`, `ForecastCoverage.start`, `ForecastCoverage.endInclusive`) are `java.time.Instant`.
   `Forecast.hourly` entries are strictly ascending by UTC `Instant` — even during a fall-back DST overlap, the two
   occurrences of the same local wall-clock hour (e.g. `02:00+02:00` and `02:00+01:00`) are distinct, ordered UTC
   instants.
2. **Location `ZoneId` for display and local bucketing; never device zone blindly.**
   Every `Place` carries its explicit `timeZone: ZoneId`. UI formatting, current-hour bucketing, and local calendar day
   boundaries always project UTC `Instant`s through `place.timeZone` — never `ZoneId.systemDefault()`.
3. **Local calendar days (`LocalDate`).**
   `DailyForecast.date` is a `java.time.LocalDate` in `place.timeZone`. Grouping hourly entries into days
   (`Forecast.hourlyByLocalDate`) uses `instant.atZone(place.timeZone).toLocalDate()`. On DST transition days this
   naturally yields 23 hourly entries on spring-forward days (e.g. `Europe/Zagreb` 2026-03-29, skipping non-existent
   `02:00`) and 25 hourly entries on fall-back days (e.g. `Europe/Zagreb` 2026-10-25, keeping both `02:00+02:00` and
   `02:00+01:00`). Day length calculations return `Duration` (`localCalendarDayDuration`) so fractional DST offsets
   (such as `Australia/Lord_Howe`'s 30-minute transitions) are preserved without truncation. `Forecast.upcomingDaily`
   filters to the half-open local date window `[today, today + maxDays)` so interior date gaps never pull past-horizon
   rows into the window.
4. **Current-hour bucket and next-24h window.**
   The current hour bucket starts at `clock.instant().atZone(place.timeZone).truncatedTo(ChronoUnit.HOURS).toInstant()`.
   Truncating the `ZonedDateTime` preserves the active `ZoneOffset` during DST overlaps and aligns properly in
   non-whole-hour zones (e.g. `Asia/Kolkata` UTC+05:30). `Forecast.next24Hours(clock)` returns hourly entries in the
   half-open window `[bucketStart, bucketStart + 24h)` of real elapsed time. Missing hours inside or at the tail of the
   window are never padded or filled from hour +25.
5. **Injected `java.time.Clock` everywhere.**
   Domain functions never call `Instant.now()`, `LocalDate.now()`, `ZonedDateTime.now()`, or `Clock.systemDefaultZone()`.
   Every time-sensitive calculation takes an injected `Clock` so unit tests stay deterministic with fixed or mutable
   clocks (`:core:testing` provides `MutableClock`).
6. **Freshness and staleness boundaries.**
   `FreshnessPolicy` defaults to 15 minutes for current conditions and 60 minutes for hourly/daily forecasts (adjustable,
   SPEC §5.3). Validity is the half-open interval `[retrievedAt, expiresAt)`: data is fresh while `now < expiresAt` and
   stale once `!now.isBefore(expiresAt)` (so age == 15 min / 60 min is stale). When `Forecast.current` is `null`,
   `isCurrentStale` is `false` and display staleness falls back to the 60-minute forecast expiry. Backward device clock
   skew (`now < retrievedAt`) clamps computed `age` to `Duration.ZERO` and treats data as fresh. `evaluateFreshness`
   captures `clock.instant()` once and derives both staleness and the current hour bucket from that single instant;
   `isBeyondCoverage` checks for an actual hourly entry at that bucket so interior gaps match `currentHourForecast`.

## Alternatives rejected
- **Storing `LocalDateTime` without offset/zone:** ambiguous during fall-back DST overlaps and requires repeated zone
  resolution for route ETA matching.
- **`kotlinx-datetime`:** adds an unnecessary third-party dependency when `minSdk = 33` ships complete `java.time`.
- **`.take(24)` for next-24h slicing:** pulls hour +25 into the 24-hour strip if a provider payload has an interior gap.
- **Device timezone (`ZoneId.systemDefault()`):** silently displays wrong local days and hours when viewing remote cities.

## Consequences
- Data adapters (W-002, W-003) must obtain/validate a `ZoneId` for every `Place` and convert API timestamps to UTC
  `Instant` at the parsing boundary.
- Presentation/UI layers (W-008, W-009) must format every `Instant` with an explicit `place.timeZone` rather than
  implicit default formatters.
- All time-dependent domain algorithms can be tested deterministically across arbitrary zones and DST transitions on the
  JVM without touching system clock or default timezone settings.
