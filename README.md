# TideWeather

An unofficial, client-side NeoForge addon for [Tide](https://github.com/Lightning-64/Tide-2) on Minecraft 1.21.1.

TideWeather adds one informational item, the **Local Weather Gauge** (`tide_weather:local_weather_gauge`,
Chinese: 现实气温计), in the same family as Tide's Climate Gauge. It reuses Tide's informational-item
GUI and item logic; only the temperature value comes from a different source: the real-world temperature
at the player's approximate location.

## Requirements

- Java 21
- Minecraft 1.21.1
- NeoForge 21.1.268
- Tide 2.1.1 (MPL-2.0); a copy for compilation is in `libs/`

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

Requires an internet connection. The weather is fetched from a third-party service and may be
unavailable or fail validation; in that case the item shows a short status message instead of a
temperature. This project is not affiliated with or endorsed by Tide's authors or the data providers.

## Building

```cmd
gradlew.bat build
```

The mod jar is written to `build/libs/`. `gradlew.bat runClient` starts a development client
(Tide must be available to that run via the `localRuntime` dependency in `build.gradle`).

## License

Project code is licensed under the Mozilla Public License 2.0 (MPL-2.0); see `LICENSE`.
Tide-2 is developed by its authors under MPL-2.0. The NeoForge MDK template notice is preserved in
`TEMPLATE_LICENSE.txt`.