# Open-source release assessment

Date: 2026-12-25
Repository: `bronya-swa/Tide-reallocation` (currently **private**, `main`)
Scope: current `main` tree after the 2026-12-25 history cleanup (Tide jar removed from git history), documentation/attribution changes, and replacement of ipwho.is with FreeIPAPI + DB-IP attribution.

## Verdict

**Conditional pass.** The code, artwork and dependency provenance are compatible with MPL-2.0 and the
repository contains no Mojang assets, decompiled Minecraft code, credentials or official-branding
claims. IP geolocation is now **opt-in by default** (`autoLocate: false`, null coordinates = no
network requests). Before public release keep the Open-Meteo and DB-IP/FreeIPAPI attribution in place
and re-check provider terms at release time.

## 1. License and provenance — PASS

| Item | Status |
| --- | --- |
| Project source | MPL-2.0 (`LICENSE` copied from the MPL-2.0 text); project files carry no conflicting license. |
| Tide 2.1.1 dependency | **Not redistributed**: the Tide jar was removed from the tracked tree and rewritten out of all branch history. Tide-reallocation only uses its public API and includes attribution/license/source notices for Tide. Local builds expect the user's own unmodified jar at `libs/tide-neoforge-1.21.1-2.1.1.jar` (git-ignored). |
| Recoloured item/HUD artwork | Derived from Tide's MPL-2.0 Climate Gauge textures; provenance and the fact that they are modified are recorded in `THIRD_PARTY_NOTICES.md`. Project is distributed under MPL-2.0, so the derivative stays under the same license. |
| Tide API usage | Public classes only (`AbstractInformationalItem`, `InformationalItem`, `Tide.CLIENT_CONFIG`), Tide item tag and creative-tab key. No Tide source was copied; no Mixin/reflection is used. |
| NeoForge MDK template | MIT notice retained in `TEMPLATE_LICENSE.txt`. Gradle wrapper jar is the standard Gradle wrapper and carries its own `META-INF/LICENSE`. |
| Game assets / decompiled code | None committed. `build/`, `run/`, `.gradle/`, `libs/` and the NeoForge artifacts are ignored by `.gitignore`; only the small Gradle wrapper jar remains a tracked binary. |

## 2. Repository content and secrets — PASS

- Tracked tree contains only own Java/resources, docs/licence files, Gradle wrapper and templates; **no Tide jar or other third-party mod binary**.
- No Minecraft client/server jar, no extracted Mojang assets, no decompiled Minecraft source, no worlds, no logs, no config files with local data.
- Scan of every reachable commit for token/private-key/AWS-key patterns found no matches.
- No credentials are embedded in source, README or history. `gh auth` stores the maintainer credential outside the repository.
- No network service is exposed; the client only makes outbound HTTPS GETs to fixed hosts.

## 3. Third-party API terms and attribution

### Open-Meteo — acceptable with attribution for non-commercial use

- Endpoint: `https://api.open-meteo.com/v1/forecast` (current `temperature_2m`). No key.
- Free plan limits: <10,000 calls/day, 5,000/hour, 600/minute; non-commercial use only.
- Data licence: CC BY 4.0 — attribution required. Attribution is in README, `THIRD_PARTY_NOTICES.md`, the bundled jar and the in-game tooltip (`Weather data: Open-Meteo.com · Location: FreeIPAPI.com / DB-IP`).
- Default refresh is every 15 min (~96 calls/day while running), well inside the limit. Failed attempts retry after 1 minute, up to 20 consecutive retries; after that automatic updates stop until settings are reapplied or the game restarts.
- Any commercial/ads/subscription fork must buy an appropriate Open-Meteo plan and retain attribution.

### FreeIPAPI / DB-IP — replaces ipwho.is

- Endpoint used: `https://free.freeipapi.com/api/v1/json/` (keyless; called once per launch only when `autoLocate: true`).
- [FreeIPAPI docs](https://freeipapi.com/docs/api-reference/get-ip-info): free server `free.freeipapi.com`, path `/api/v1/`, no account or API key; **10 requests per 10 seconds, up to 60 per minute**. Paid plans use different servers/paths.
- [FreeIPAPI Terms of Use](https://freeipapi.com/terms) (updated 2025-07-02): free and paid plans exist; abuse/excessive-request restrictions apply; service is provided as-is. No registration contradiction like the old provider was found for the documented free endpoint.
- [FreeIPAPI Privacy Policy](https://freeipapi.com/privacy): API request logs may be collected for monitoring, performance and debugging. README discloses this.
- FreeIPAPI's [Data Sources](https://freeipapi.com/data-sources) page lists **IP Geolocation by DB-IP**, licensed [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), which requires attribution to DB-IP. Attribution is given in README, `THIRD_PARTY_NOTICES.md`, the bundled jar, mod metadata and the in-game tooltip (`Location: FreeIPAPI.com / DB-IP`). Neither FreeIPAPI nor DB-IP endorses the project.
- **History:** ipwho.is was removed from the code and current docs because its documentation/pricing advertised no signup while its Terms mentioned email registration. The current implementation uses FreeIPAPI; keep the old-manual-coordinates mode for users who do not want IP geolocation.

## 4. Privacy — LOW RISK, documented

- Only after auto-location is enabled does the client send its public IP implicitly to FreeIPAPI; reads only `latitude` and `longitude`, and ignores the returned `ipAddress`, `cityName` and all other fields. The default config (`autoLocate: false`, null coordinates) sends no IP-geolocation or weather request.
- Sends city-level coordinates (4-decimal rounding) to Open-Meteo; no account identifiers, no game player names, no UUIDs.
- No IP or geolocation response is persisted to config. Success logs, including **DEBUG**, contain only a generic status message; city names, coordinates and real temperatures are never logged. HTTP responses are limited to 64 KiB, must use `application/json`, and redirects are not followed.
- Default configuration (`autoLocate: false`, null coordinates) sends no network request. **`autoLocate: false` is not an offline mode:** manual coordinates mode (`autoLocate: false` with latitude/longitude filled) sends only the weather request (including those coordinates) to Open-Meteo and removes only the IP geolocation request.
- README discloses all of the above.

## 5. Content and trademark — PASS

- README explicitly calls the project an unofficial addon and disclaims affiliation with Tide's authors, Mojang/Microsoft, NeoForge, FreeIPAPI, DB-IP and Open-Meteo.
- No Mojang/Microsoft/NeoForge/Tide logos, names or icons are used to imply official status. The item icon is a recoloured derivative of Tide's MPL artwork and is credited.
- The repository does not include a Minecraft jar or modpack redistribution.

## 6. Remaining actions before switching the repository to public

1. Before public release re-check the current [FreeIPAPI Terms](https://freeipapi.com/terms), [Privacy Policy](https://freeipapi.com/privacy) and [DB-IP attribution requirements](https://db-ip.com/); keep the attribution visible.
2. Keep the Open-Meteo attribution and non-commercial limits in mind for future builds.
3. Keep `LICENSE`, `TEMPLATE_LICENSE.txt`, `THIRD_PARTY_NOTICES.md` and `licenses/Tide-2/LICENSE.txt` in the public tree; do not remove or rewrite the MPL notices when publishing releases.
4. Re-run this checklist after any new dependency or asset is added.

## 7. Network opt-in default update

As of 2026-12-25, `WeatherConfig.autoLocate` defaults to **false** and the generated default config has null coordinates. With that default the client sends **no** IP geolocation request and **no** weather request; `ClientWeatherService` stays idle. The user must explicitly enable `"autoLocate": true` in the in-game settings screen (applies immediately) or in the config file (restart required) to enable IP geolocation + weather, or fill manual `latitude`/`longitude` to enable only the weather request. The settings screen also supports live save-and-apply through `ClientWeatherService.applyConfig`, with stale in-flight results discarded.

## 8. Release jar packaging check (2026-12-25, after provider replacement)

Verified the repacked artifact `build/libs/tide_reallocation-0.1.0.jar` (46,286 bytes, SHA-256
`EA0207F35B4B53812670C7F19E6DE4E843C138413E84DD257A5BE091E0B6D51C`):

- 23 file entries including the in-game config screen class, **no nested `.jar`/`.zip`**, **no `com/li64/tide` classes** and no original Tide
  Climate Gauge assets or Tide jar. The only Tide-namespace files are Tide-reallocation's own recoloured HUD
  icon (`assets/tide/.../local_weather_gauge.png`) and additive tag (`data/tide/tags/item/informational.json`).
- Legal documents bundled in the jar and byte-identical to the repository copies:
  `META-INF/LICENSE` (MPL-2.0), `META-INF/TEMPLATE_LICENSE.txt` (MIT template notice),
  `META-INF/THIRD_PARTY_NOTICES.md`, and `META-INF/licenses/Tide-2/LICENSE.txt`.
- `META-INF/neoforge.mods.toml` declares `license="MPL-2.0"`, `displayURL` and `issueTrackerURL`
  point to the source repository, and the description carries Open-Meteo (CC BY 4.0), FreeIPAPI and
  DB-IP attribution. The in-game tooltip credit line was updated to the same providers.

The jar is built by `build.gradle`'s `processResources` block, so these files are included on every
subsequent build rather than only patched into one artifact.