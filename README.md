# Tide-reallocation

[简体中文](README.zh-CN.md) | English

An unofficial, client-side NeoForge addon for [Tide](https://github.com/Lightning-64/Tide-2) on Minecraft 1.21.1.

Tide-reallocation adds one informational item, the **Local Weather Gauge** (`tide_reallocation:local_weather_gauge`,
Chinese: 现实气温计) in the same family as Tide's Climate Gauge. It reuses Tide's informational-item
GUI and item logic; only the temperature value comes from a different source: the real-world temperature
at the player's approximate location.

## Requirements

- Java 21
- Minecraft 1.21.1
- NeoForge 21.1.268
- Tide 2.1.1 (MPL-2.0), installed separately in Minecraft. For local builds, copy `tide-neoforge-1.21.1-2.1.1.jar` into `libs/` (git-ignored; not redistributed).

Intended scope: the local single-player client (integrated server). Dedicated servers and LAN
clients without the mod are not supported.

## How it works

- `LocalWeatherGaugeItem` extends Tide's `AbstractInformationalItem`. Tooltips, the right-click
  action-bar message, click sound, HUD row and refresh timing are Tide's existing behaviour.
  The item is added to the `tide:informational` item tag and to Tide's creative tab.
- `ClientWeatherService` runs one daemon background thread. **By default it is idle and sends no network requests**: `autoLocate` defaults to `false` and `latitude`/`longitude` are `null`. To enable it, set auto-locate ON in the in-game settings screen (mod list → Tide-reallocation → Config) or edit the config file and restart the game: it then resolves an approximate location via FreeIPAPI and fetches the current 2 m air temperature from Open-Meteo (`api.open-meteo.com`, no API key), refreshing every `refreshMinutes` (default 15). Saving the in-game screen applies immediately and also starts a new request when a location source is configured. Alternatively, leave `autoLocate` false and fill in manual coordinates to allow only the weather request. Failed attempts retry after 1 minute, up to 20 consecutive retries; after that automatic updates stop until settings are reapplied or the game restarts. The last successful value is kept.
- The client and integrated server share the same JVM, so the item reads the latest cached value
  through a thread-safe in-memory snapshot. No network call happens on the render/server thread.
- The temperature unit follows Tide's existing `useFahrenheit` client setting.
- The HUD icon path follows Tide's hard-coded `assets/tide/textures/gui/info_icons/<item path>.png`
  convention; the item texture is under `assets/tide_reallocation/textures/item/`.

## Crafting

The Local Weather Gauge is crafted with a shapeless recipe:

- Tide's **Climate Gauge** (`tide:climate_gauge`)
- 1 × Compass
- 1 × Blue Dye

The recipe is unlocked in the recipe book once the player has a Climate Gauge. The item can also be
obtained from the Tide creative tab or with `/give @s tide_reallocation:local_weather_gauge`.

## Configuration

Open the mod list, select **Tide-reallocation**, and click **Config** to edit the settings in game. Clicking **Save & Apply** writes the same JSON file shown below and applies the changes immediately (no restart required): turning auto-locate on starts a FreeIPAPI lookup and a weather request; entering manual coordinates starts a weather request; turning auto-locate off and clearing both coordinates makes the service idle and sends no request.

File: `config/tide_reallocation-client.json` (created on first launch).

```json
{
  "autoLocate": false,
  "latitude": null,
  "longitude": null,
  "refreshMinutes": 15
}
```

- `autoLocate` (**default `false`**): set to `true` to opt in to IP geolocation and the weather request at startup. When `false` and no manual coordinates are set, no request is sent.
- **`autoLocate: false` alone is not offline mode.** If manual `latitude`/`longitude` are valid, those coordinates are still sent to Open-Meteo for the weather request. No network request is made only when `autoLocate` is false and both coordinates are null/invalid.
- `latitude` / `longitude`: with `autoLocate` false, fill both in to pin a location manually; this enables the weather request only (no IP geolocation).
- `refreshMinutes`: weather refresh interval, clamped to 1–1440 minutes.
- Changes made through the in-game settings screen apply immediately. If you edit this file by hand while the game is running, the service will not see it until you restart the game (the file is read once at client startup).
- Configuration is treated as untrusted input. `refreshMinutes` is clamped to 1–1440; non-finite coordinates (for example the JSON number `1e400`, which becomes `Infinity`) are treated as unset (`null`); finite out-of-range coordinates remain visible in the settings screen but are rejected with a range error on save. If the JSON cannot be read at all, built-in defaults are used and a warning is written to the log.

## External APIs and attribution

Tide-reallocation can contact two third-party HTTPS services from the client and has **no backend, no API
keys and no telemetry**. These are the only external APIs it uses. **With the default configuration
(`autoLocate: false`, null coordinates) it contacts neither service.** Enabling `autoLocate` or
setting manual coordinates starts the requests described below. **`autoLocate: false` does not disable the weather request when manual coordinates are filled in: those coordinates are sent to Open-Meteo.**

| Provider | Request | Frequency | What leaves the client | What is kept |
| --- | --- | --- | --- | --- |
| [FreeIPAPI](https://freeipapi.com/) | `GET https://free.freeipapi.com/api/v1/json/` | Only after the user sets `autoLocate: true`: once per game launch; failed attempts retry after 1 minute, up to 20 consecutive retries | No query/body payload; the service necessarily sees the request's source IP | Only `latitude` and `longitude` are read from the response. `ipAddress`, `cityName` and all other fields are ignored, never stored and never logged |
| [Open-Meteo](https://open-meteo.com/) | `GET https://api.open-meteo.com/v1/forecast?...&current=temperature_2m&temperature_unit=celsius&timezone=auto` | After `autoLocate: true` or valid manual coordinates: at startup, then every `refreshMinutes` (default 15); failed attempts retry after 1 minute, up to 20 consecutive retries | Latitude/longitude rounded to 4 decimals and fixed query parameters; a `Tide-reallocation/0.1.1` User-Agent | The current `temperature_2m` value in °C |

**Attribution and provider terms**

- **Weather data by [Open-Meteo.com](https://open-meteo.com/)**. Open-Meteo data is licensed under
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); attribution is required. The free API
  is for non-commercial use below 10,000 calls/day, 5,000/hour and 600/minute. Tide-reallocation is a free,
  non-commercial open-source project and, when enabled, makes about 1 call per 15 minutes while running. See
  [Open-Meteo Terms](https://open-meteo.com/en/terms). Commercial forks or ad-supported builds must
  arrange their own API plan and keep attribution.
- **Approximate IP geolocation by [FreeIPAPI](https://freeipapi.com/)**, which lists
  [DB-IP](https://db-ip.com/) among its data sources. FreeIPAPI's
  [API docs](https://freeipapi.com/docs/api-reference/get-ip-info) describe a keyless free endpoint
  (10 requests per 10 seconds, up to 60 per minute; no account or API key); see its
  [Terms of Use](https://freeipapi.com/terms). Its
  [Privacy Policy](https://freeipapi.com/privacy) says API request logs may be collected for
  monitoring, performance and debugging. **IP Geolocation by DB-IP** is licensed under
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); attribution is given here and in the
  in-game tooltip. FreeIPAPI and DB-IP do not endorse this project.
- The in-game item tooltip includes the short credit line
  `Weather data: Open-Meteo.com · Location: FreeIPAPI.com / DB-IP`.
- Weather and location data are not redistributed by this repository.

**Privacy note:** by default `autoLocate` is `false` and no coordinates are set, so no network
request is sent. Only after you opt in with `"autoLocate": true` does Tide-reallocation send a
request to FreeIPAPI; the approximate location is city-level, derived from the public IP, not GPS. The
`ipAddress`, `cityName` and other unnecessary fields returned by FreeIPAPI are ignored and never
written to the config file or logged. Success logs, including DEBUG, contain only a generic status
message; neither city names nor real temperatures are logged. To avoid the IP geolocation request
while still showing weather, leave `autoLocate` false and fill in manual `latitude`/`longitude`
instead (only the Open-Meteo request is then sent).

No network call is made on the render thread. HTTP timeouts are 6 s connect / 10 s request; a single
response body is limited to 64 KiB, must have an `application/json` content type, and redirects are
not followed. All request/parse failures are caught; the item then shows a short status message or
keeps the last good value. After 20 consecutive failed retries, automatic updates stop until
settings are reapplied or the game restarts.

When enabled or configured with coordinates, requires an internet connection. The weather is fetched from a third-party service and may be
unavailable or inaccurate; in that case the item shows a short status message instead of a
temperature. This project is not affiliated with or endorsed by Tide's authors, Mojang/Microsoft,
NeoForge, FreeIPAPI, DB-IP or Open-Meteo.

## Building

```cmd
gradlew.bat build
```

The mod jar is written to `build/libs/`. `gradlew.bat runClient` starts a development client
(Tide must be available to that run via the `localRuntime` dependency in `build.gradle`).

## Release notes

See [CHANGELOG.md](CHANGELOG.md) for version history and the v0.1.1 release notes.

## License

Project code is licensed under the Mozilla Public License 2.0 (MPL-2.0); see `LICENSE`.
Tide-2 is developed by its authors under MPL-2.0. The NeoForge MDK template notice is preserved in
`TEMPLATE_LICENSE.txt`. See `THIRD_PARTY_NOTICES.md` for Tide attribution and modified artwork.

The distributed `tide_reallocation-0.1.1.jar` bundles copies of `LICENSE`, `TEMPLATE_LICENSE.txt`,
`THIRD_PARTY_NOTICES.md` and `licenses/Tide-2/LICENSE.txt` under `META-INF/`. Its mod metadata also
declares `license="MPL-2.0"` and links to the source repository.

The pre-publication review is in [OPEN_SOURCE_ASSESSMENT.md](OPEN_SOURCE_ASSESSMENT.md).