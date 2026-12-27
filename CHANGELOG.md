# Changelog

All notable changes to Tide-reallocation are documented in this file. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and versions follow
[Semantic Versioning](https://semver.org/).

## [0.1.1] - 2026-12-27

Stability, privacy and network-hardening release. The item registry ID, recipe and tag, config file
path/schema, and supported Minecraft/NeoForge environment are unchanged from 0.1.0.

### Fixed

- **Configuration screen failure on non-finite coordinates.** A hand-edited or damaged config such
  as `"latitude": 1e400` (parsed as `Infinity`) no longer aborts settings-screen initialization with
  `NumberFormatException`, leaving missing input boxes and buttons. Non-finite latitude/longitude
  values are treated as unset (`null`) during config normalization, and coordinate formatting has a
  defensive finite-value guard. Finite out-of-range values remain visible and are rejected with a
  range error on save.
- **Bounded weather retries.** Failed refreshes now stop after 20 consecutive one-minute retries
  instead of retrying indefinitely. The retry counter resets after a successful refresh or when
  settings are reapplied; the last successful value is still kept.
- **Logging no longer happens while holding `STATE_LOCK`.** Failure warnings and the retry-exhausted
  warning are emitted after the synchronized block, so a slow logging backend cannot block settings
  application.
- **English settings notice fits its layout.** The inline note was shortened so it no longer overlaps
  the auto-locate toggle at small GUI sizes; it still explains that auto-locate OFF is not the same
  as offline mode.

### Security and privacy

- **Hardened provider HTTP handling.** A single response body is limited to 64 KiB, the response
  must have an `application/json` content type, and redirects are not followed. Existing 6 s connect
  and 10 s request timeouts are unchanged.
- **Generic success logging only.** Successful weather refreshes log only
  `Tide-reallocation weather refresh succeeded` at DEBUG level. City names, coordinates and real
  temperatures are no longer logged; FreeIPAPI's `ipAddress` and `cityName` fields are not parsed or
  stored.
- README, README.zh-CN and OPEN_SOURCE_ASSESSMENT were updated to match the new retry, logging and
  HTTP behavior.

### Changed

- Version bumped to **0.1.1**, including the outgoing User-Agent (`Tide-reallocation/0.1.1`) and
  documentation artifact names.
- Default network behavior is unchanged: `autoLocate` defaults to `false`, coordinates default to
  `null`, and the service stays idle (no requests) until a location source is configured.

### Upgrade notes

- Drop-in update for 0.1.0. No config migration is required; existing `tide_reallocation-client.json`
  files remain valid. Non-finite coordinates, if present, are treated as unset in memory.
- Debug logs written by 0.1.0 or earlier may contain city-level location names and real temperatures.
  Do not publish raw historical debug logs; use logs produced by 0.1.1 or redact them before sharing.

## [0.1.0] - 2026-12-25

Initial public release.

- Local Weather Gauge (`tide_reallocation:local_weather_gauge`) informational item and HUD entry.
- Opt-in approximate IP geolocation through FreeIPAPI and real-world temperature through Open-Meteo.
- Manual latitude/longitude mode, immediate-apply in-game settings screen and config file.
- Shapeless recipe using Tide's Climate Gauge, a compass and blue dye; recipe-book unlock.
- MPL-2.0 licensing and third-party/provider attribution.

[0.1.1]: https://github.com/bronya-swa/Tide-reallocation/releases/tag/v0.1.1
[0.1.0]: https://github.com/bronya-swa/Tide-reallocation/releases/tag/v0.1.0
