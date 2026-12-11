# Demo script

A walkthrough of about six minutes for a reviewer or an interview, using the debug build on an emulator or phone
running Android 13 (API 33) or later: Weather first, then Journey. Captures are in the
[README](../README.md#screenshots).

## Before you start

- Install a fresh build: `./gradlew :app:installDebug`. To show first run again, clear the app data with
  `adb shell pm clear com.mobile.skwirl`.
- Keep the network on for the first part. On an emulator, prefer the **Search** path for location: the stock emulator
  has no network location provider, so **Use my location** with *Approximate* times out there (see the README limits).
- Turn on **Show taps** in Developer options when recording.

## 1. First launch (30 s)

1. Launch Skwirl. The squirrel splash scene appears with no artificial delay. As it leaves, the squirrel hops across
   the sky and its paw prints become the SKWIRL wordmark (about 2.3 s). Tap anywhere to skip it.
2. The welcome screen shows the squirrel waving in a meadow and two actions: **Search for a place** and
   **Use my location**. No permission is requested yet.

Point to make: location is optional and requested only when asked for. The core app works with search alone.

## 2. Search and forecast (60 s)

1. Tap **Search for a place** and type `Split`. Results show the region and country, so places with the same name
   can be told apart.
2. Choose **Split, Split-Dalmatia County, Croatia**. The dashboard shows the current conditions, feels-like, the
   high and low, and the source time and retrieval time with Open-Meteo attribution.
3. The mascot's pose and remark follow the weather. Tap the squirrel a few times to cycle its remarks.
4. Scroll to **Next 24 hours**. Tap **View as list** to show the accessible list alternative to the chart.
5. Scroll to **7 days** for the daily outlook.

Point to make: each value has a text equivalent. The chart is never the only way to read the data.

## 3. Places (30 s)

1. Tap the bookmark to save Split.
2. Open the place selector from the title and switch to another saved or recent place.
3. Close and reopen the app. The last place is restored.

## 4. Offline (45 s)

1. With a forecast loaded, turn on airplane mode and reopen the app.
2. The cached forecast is shown with its age instead of an error.
3. Turn the network back on. The forecast refreshes on reconnect.

Point to make: the data layer serves the Room cache through domain contracts, and refresh is driven by connectivity.

## 5. Current location (45 s, physical device preferred)

1. From the welcome or search screen, tap **Use my location** and choose *While using the app*.
2. The app shows **Finding your location…** with **Cancel**, then the forecast for the nearest town.
3. Optional edge cases: **Don't allow** shows a calm message and keeps search available. Denying twice shows
   **Open settings for Skwirl**. With device location off, the app says so and links to settings.

Point to make: the fix is rounded to 0.01° before it leaves the device, and it is never logged.

## 6. Settings, language and themes (30 s)

1. Open **More options → Settings**. Switch **Language** to *Hrvatski*: the app changes language without changing
   the system language.
2. Show **What providers receive** and the data-source attributions.
3. Switch the system to dark theme to show the dark palette, then back.

## 7. Journey (90 s)

1. Open the **Journey** tab. Choose **From** *Krk* and **To** *Zagreb* (any two places work), keep the departure at
   **Now** and tap **Plan route**.
2. The sky and the big numeral show the arrival time; the mascot names the worst stretch ("Wind gusts around 23:55").
   **Trip at a glance** gives the overall risk, the share of the drive in calm weather, distance and driving time.
3. Scroll to **Along the way**: each checkpoint has its time, road and nearest town, and its hazards as icon, word and
   colour. Tap one to see its forecast on the map and in detail.
4. Tap **30 min later** a few times. The timeline is re-evaluated offline from forecasts already fetched, without a
   new request.
5. Open **Smart Departure**: the best departure in the next 24 hours, with **Show details** for the reasons and the
   alternatives. Apply it, then **Save trip**.

Points to make: routing and the map need no key (OSRM, MapLibre + OpenFreeMap); a Mapbox token switches routing to
Mapbox with live traffic. The route logic is pure Kotlin in `:core:domain` and tested without Android. If the
services cannot be reached, a labelled demo route (**Try demo · Krk → Zagreb**) keeps the flow usable.

## 8. Accessibility (optional, 30 s)

- Turn on TalkBack and swipe through the dashboard. The mascot artwork is decorative; its remark is read as text.
- Set the largest font size. The layout reflows, and the mascot is hidden to keep room for the data.
- Turn on **Remove animations**. The launch intro is not shown, and the splash and sky scenes show their final frame
  without motion. With TalkBack on, the intro is not shown either.

## If something goes wrong

- No network and no cached forecast: there is nothing to show offline yet. Reconnect, then search.
- Location times out: use search. This is expected on an emulator with *Approximate* location.
