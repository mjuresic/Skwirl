# ADR-0009 — Weather provider: Open-Meteo, and how its responses are read

**Status:** Accepted (W-002). **Date:** 2026-12-07

## Context
SPEC §5.1 names Open-Meteo for forecasts and requires its schema, units, limits and terms to be verified. The app must
work for a reviewer without accounts or secrets (SPEC §9), and subscriptions or API keys must not be needed.

## Provider check (read 2026-12-07)

| Claim | Source |
|---|---|
| Free API is for **non-commercial** use only; apps with subscriptions or ads, and commercial products or promotional activities, count as commercial | https://open-meteo.com/en/terms |
| Limits: 600 calls/minute, 5 000/hour, 10 000/day, 300 000/month, counted by IP address and application; abusive clients may be blocked | https://open-meteo.com/en/terms |
| No warranty of accuracy or availability; no uptime guarantee on the free tier | https://open-meteo.com/en/terms, https://open-meteo.com/en/pricing |
| Requests with more than 10 variables or more than 2 weeks count as more than one call | https://open-meteo.com/en/pricing |
| Data is CC BY 4.0. A link such as "Weather data by Open-Meteo.com" must appear next to any place the data is shown; changes must be indicated | https://open-meteo.com/en/licence |
| Server logs of the free API may contain coordinates and are deleted after 90 days | https://open-meteo.com/en/terms |
| Parameters, units, WMO codes, error shape, array response for several locations, fixed UTC offset per response | https://open-meteo.com/en/docs |

One request as Skwirl builds it (24 variables, 8 days, one location) was charged 2.4 calls (`X-RateLimit-Cost: 2.4`
from a live run of the client), so 10 000 calls/day is about 4 100 forecast requests.

## Decision

1. **Use the free Open-Meteo forecast API** (`https://api.open-meteo.com/v1/forecast`), no key.
2. **This is acceptable only while Skwirl is a non-commercial showcase.** The terms count "promotional activities" as
   commercial and do not mention job interviews; treating an unpublished interview project as non-commercial is our
   reading, not the provider's confirmation. If usage becomes commercial, the project owner decides on the licence or
   provider before that use, and the decision is recorded in a new ADR.
3. **Attribution is a UI requirement:** every screen showing this data shows a visible link to `https://open-meteo.com/`
   and the CC BY 4.0 licence is linked from the app's source/licence information. `Forecast.source` carries the link.
4. **Time:** `timeformat=unixtime` with `timezone=<place zone>`, `forecast_days=8`.
   - Instants are unambiguous, including across DST (ADR-0008).
   - The provider applies the offset valid **at request time** to the whole response. Daily dates are therefore read as
     `epoch + utc_offset_seconds`; converting through the zone rules would shift dates after a DST change.
   - Consequence accepted: after a DST change inside the range, the provider's daily aggregates cover a window one hour
     off the true local day. Hourly data is unaffected and is grouped by the place zone in the domain.
   - Eight days leaves seven local days after cached data crosses midnight.
5. **Units** are requested explicitly: °C, km/h, mm. Snowfall comes in cm and visibility in m.
6. **Never invent data:**
   - `null` or impossible values stay `null`; unrecognised WMO codes become `WeatherCondition.Unknown`.
   - A variable whose array length differs from `time` is **dropped whole** and reported as a `MappingWarning`.
     Truncating or padding could attach values to the wrong hour.
   - A block with an unusable time axis is dropped the same way. A payload without any weather value is
     `WeatherError.Parse` (point 9).
   - Polar day/night placeholders for sunrise/sunset (observed: day start, and day start or the next day start) become
     `null`.
7. **Several locations** (for J-006): the response is an array in request order; entries after the first carry
   `location_id`. Results are associated by order, never by the returned grid-cell coordinates. A count mismatch, a
   wrong `location_id`, or a missing one after the first entry is a parse error. One unusable entry fails the whole response; J-006 may refine that.
8. **Resilience:** at most **three requests per fetch**: two retries (500 ms, then 1 s) for transport errors, 5xx, and
   429 with `Retry-After` up to 10 s. A longer `Retry-After` is never waited out, and a 429 without one is not retried.
   Timeouts: connect 10 s, read 10 s, call 20 s.
   - Counting calls is not enough: OkHttp 5.5.1 (`RetryAndFollowUpInterceptor`, read at source) can resend inside one
     call. The forecast client therefore derives a client from whatever it is given that turns off connection-failure
     retry (also 408), redirects and authenticators, and pins HTTP/1.1 (421 needs coalesced HTTP/2; both Open-Meteo
     hosts negotiated only HTTP/1.1 on 2026-12-07).
   - The 503 follow-up has no setting, so a network interceptor removes `Retry-After: 0` from a 503, and caps a value
     too large for an Int, which OkHttp would fail to parse.
   - Trade-off: a stale pooled connection is now recovered by our own retry (after 500 ms) instead of silently by OkHttp.
     Redirects surface as `WeatherError.Http`.
9. **Usable data:** a response must contain at least one weather value (sun times and timestamps do not count); otherwise it is
   `WeatherError.Parse`, so an empty refresh cannot pass as a forecast.
10. **Privacy:** HTTPS only; debug logging (off unless the app enables it) records method, path, status and duration.
   `WeatherError.detail` holds fixed text or an exception class name, because provider error messages and serializer
   messages quote request values. The path of this endpoint carries no user data.
11. **Stack:** Retrofit 3 declares the endpoint, OkHttp 5 transports it, kotlinx.serialization decodes. The body is
    parsed by our own parser (the root may be an object or an array), so no Retrofit converter artifact is used.

## Alternatives rejected
- **OpenWeather, WeatherAPI, Tomorrow.io and similar keyed services:** each needs an account and a key in the client or a
  proxy, which breaks the no-secrets reviewer build. Their current terms were not reviewed for this decision.
- **MET Norway (api.met.no):** keyless and openly licensed as far as we know, but not what SPEC §5.1 asks for and it has
  no matching geocoding service. Not reviewed in detail.
- **Self-hosting the open-source Open-Meteo server:** infrastructure cost with no benefit at showcase volume.
- **`timeformat=iso8601`:** local strings with one fixed offset are ambiguous or wrong around DST.
- **Failing the whole response on one bad array:** hides good data over a single broken variable.

## Consequences
- W-004/W-005 decide whether a partial forecast (non-empty warnings) may replace a more complete cached one.
- Hourly precipitation, probability, rain, snowfall and gusts describe the hour **before** their timestamp, and current
  precipitation the previous 15 minutes. Timestamps are stored as sent; UI labels and route sampling (J-006) must respect
  this.
- UI tasks (W-008 and later) own the visible attribution.
- Rate limits are shared by everyone behind one IP address; caching (W-004) is what keeps usage low.

## Geocoding (W-003, read 2026-12-08)

Place search uses `https://geocoding-api.open-meteo.com/v1/search` (`name`, `count`, `language`, `format=json`), no key,
under the same non-commercial condition as the forecast.

| Claim | Source |
|---|---|
| `count` defaults to 10, maximum 100; `language` defaults to `en`; two characters match exactly, three or more by prefix, ignoring case and diacritics; empty fields are omitted; location data is based on GeoNames | https://open-meteo.com/en/docs/geocoding-api |
| No match: HTTP 200 without a `results` key. One character: the same. `count=101`: HTTP 400 `{"error":true,"reason":…}` | live calls to the endpoint |
| GeoNames data is CC BY 4.0 | https://www.geonames.org/about.html |

- A result becomes a `Place` only with a name, valid coordinates and a time zone `ZoneId` accepts. Others are skipped
  with a typed warning; if nothing in a non-empty response is usable, it is `WeatherError.Parse`, not "no match".
- `region` is `admin1`. Results in one response that share name, `admin1` and country get `"admin2, admin1"`, so the
  same place can carry a different `region` in another search. Do not use `region` as part of a saved place's identity.
- Errors, retries, the three-request budget and logging are shared with the forecast client. The query travels only in
  the URL query string, which is never logged; the provider's server logs are outside our control.
- Screens showing results should credit GeoNames next to the Open-Meteo link (W-011).
