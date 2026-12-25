# TideWeather

[简体中文](README.zh-CN.md) | English

An unofficial, client-side NeoForge addon for [Tide](https://github.com/Lightning-64/Tide-2) on Minecraft 1.21.1.

TideWeather adds one informational item, the **Local Weather Gauge** (`tide_weather:local_weather_gauge`,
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
- `ClientWeatherService` runs one daemon background thread. At startup it resolves an approximate
  location (IP geolocation via `ipwho.is`) and fetches the current 2 m air temperature from
  Open-Meteo (`api.open-meteo.com`, no API key). It then refreshes every `refreshMinutes`
  (default 15). Failed requests retry after 1 minute; the last successful value is kept.
- The client and integrated server share the same JVM, so the item reads the latest cached value
  through a thread-safe in-memory snapshot. No network call happens on the render/server thread.
- The temperature unit follows Tide's existing `useFahrenheit` client setting.
- The HUD icon path follows Tide's hard-coded `assets/tide/textures/gui/info_icons/<item path>.png`
  convention; the item texture is under `assets/tide_weather/textures/item/`.

## Crafting

The Local Weather Gauge is crafted with a shapeless recipe:

- Tide's **Climate Gauge** (`tide:climate_gauge`)
- 1 × Compass
- 1 × Blue Dye

The recipe is unlocked in the recipe book once the player has a Climate Gauge. The item can also be
obtained from the Tide creative tab or with `/give @s tide_weather:local_weather_gauge`.

## Configuration

File: `config/tide_weather-client.json` (created on first launch).

```json
{
  "autoLocate": true,
  "latitude": null,
  "longitude": null,
  "refreshMinutes": 15
}
```

- `autoLocate`: `true` resolves an approximate location from the public IP at startup.
- `latitude` / `longitude`: set `autoLocate` to `false` and fill these in to pin a location manually.
- `refreshMinutes`: weather refresh interval, clamped to 1–1440 minutes.

## External APIs and attribution

TideWeather contacts two third-party HTTPS services from the client and has **no backend, no API
keys and no telemetry**. These are the only external APIs it uses.

| Provider | Request | Frequency | What leaves the client | What is kept |
| --- | --- | --- | --- | --- |
| [ipwho.is](https://ipwho.is/) (IPWhois.io) | `GET https://ipwho.is/` | Once per game launch in auto-locate mode; retried on failure | No query/body payload; the service necessarily sees the request's source IP | Only `latitude`, `longitude` and `city` are read from the response. The IP field in the response is ignored and never stored |
| [Open-Meteo](https://open-meteo.com/) | `GET https://api.open-meteo.com/v1/forecast?...&current=temperature_2m&temperature_unit=celsius&timezone=auto` | At startup, then every `refreshMinutes` (default 15); failures retry after 1 minute | Latitude/longitude rounded to 4 decimals and fixed query parameters; a `TideWeather/0.1.0` User-Agent | The current `temperature_2m` value in °C |

**Attribution and provider terms**

- **Weather data by [Open-Meteo.com](https://open-meteo.com/)**. Open-Meteo data is licensed under
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); attribution is required. The free API
  is for non-commercial use below 10,000 calls/day, 5,000/hour and 600/minute. TideWeather is a free,
  non-commercial open-source project and makes about 1 call per 15 minutes while running. See
  [Open-Meteo Terms](https://open-meteo.com/en/terms). Commercial forks or ad-supported builds must
  arrange their own API plan and keep attribution.
- **Approximate IP geolocation by [ipwho.is](https://ipwho.is/) / IPWhois.io.** The documentation
  describes a keyless free endpoint with 1,000 requests/day per client IP address. The IPWhois.io
  [Terms of Service](https://ipwhois.io/terms) mention registering with a valid email and describe
  account use as personal/internal business use, while its pricing page says the free endpoint needs
  no signup. This wording should be reviewed before a public, high-volume release.
- The in-game item tooltip includes the short credit line
  `Weather data: Open-Meteo.com · Location: ipwho.is`.
- Weather and location data are not redistributed by this repository.

**Privacy note:** location is approximate (city-level, derived from the public IP, not GPS). The IP
returned by ipwho.is is ignored; no IP is written to the config file. The city name and temperature
are written to the standard Minecraft log at INFO level (the city is not shown in the HUD). Set
`"autoLocate": false` and fill in coordinates to avoid the geolocation request entirely.

No network call is made on the render thread. HTTP timeouts are 6 s connect / 10 s request. All
request/parse failures are caught; the item then shows a short status message or keeps the last good
value.

Requires an internet connection. The weather is fetched from a third-party service and may be
unavailable or inaccurate; in that case the item shows a short status message instead of a
temperature. This project is not affiliated with or endorsed by Tide's authors, Mojang/Microsoft,
NeoForge, IPWhois.io or Open-Meteo.

## Building

```cmd
gradlew.bat build
```

The mod jar is written to `build/libs/`. `gradlew.bat runClient` starts a development client
(Tide must be available to that run via the `localRuntime` dependency in `build.gradle`).

## License

Project code is licensed under the Mozilla Public License 2.0 (MPL-2.0); see `LICENSE`.
Tide-2 is developed by its authors under MPL-2.0. The NeoForge MDK template notice is preserved in
`TEMPLATE_LICENSE.txt`. See `THIRD_PARTY_NOTICES.md` for Tide attribution and modified artwork.

The pre-publication review is in [OPEN_SOURCE_ASSESSMENT.md](OPEN_SOURCE_ASSESSMENT.md).