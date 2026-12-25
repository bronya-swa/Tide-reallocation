# Open-source release assessment

Date: 2026-12-25
Repository: `bronya-swa/TideWeather-for-1.21.1-neoforge` (currently **private**, `main`)
Scope: current `main` tree after the 2026-12-25 history cleanup (Tide jar removed from git history), including documentation/attribution changes.

## Verdict

**Conditional pass.** The code, artwork and dependency provenance are compatible with MPL-2.0 and the
repository contains no Mojang assets, decompiled Minecraft code, credentials or official-branding
claims. IPWhois.io geolocation is now **opt-in by default** (`autoLocate: false`, null coordinates = no network requests). This mitigates the IPWhois.io terms ambiguity for default installs; review those terms again before high-volume promotion and keep the Open-Meteo attribution in every distributed build.

## 1. License and provenance — PASS

| Item | Status |
| --- | --- |
| Project source | MPL-2.0 (`LICENSE` copied from the MPL-2.0 text); project files carry no conflicting license. |
| Tide 2.1.1 dependency | **Not redistributed**: the Tide jar was removed from the tracked tree and rewritten out of all branch history. TideWeather only uses its public API and includes attribution/license/source notices for Tide. Local builds expect the user's own unmodified jar at `libs/tide-neoforge-1.21.1-2.1.1.jar` (git-ignored). |
| Recoloured item/HUD artwork | Derived from Tide's MPL-2.0 Climate Gauge textures; provenance and the fact that they are modified are recorded in `THIRD_PARTY_NOTICES.md`. Project is distributed under MPL-2.0, so the derivative stays under the same license. |
| Tide API usage | Public classes only (`AbstractInformationalItem`, `InformationalItem`, `Tide.CLIENT_CONFIG`), Tide item tag and creative-tab key. No Tide source was copied; no Mixin/reflection is used. |
| NeoForge MDK template | MIT notice retained in `TEMPLATE_LICENSE.txt`. Gradle wrapper jar is the standard Gradle wrapper and carries its own `META-INF/LICENSE`. |
| Game assets / decompiled code | None committed. `build/`, `run/`, `.gradle/`, `libs/` and the NeoForge artifacts are ignored by `.gitignore`; only the small Gradle wrapper jar remains a tracked binary. |

## 2. Repository content and secrets — PASS

- Tracked tree contains only own Java/resources, docs/licence files, Gradle wrapper and templates; **no Tide jar or other third-party mod binary**. The provider date/source notes above are retained for attribution only.
- No Minecraft client/server jar, no extracted Mojang assets, no decompiled Minecraft source, no worlds, no logs, no config files with local data.
- Scan of every reachable commit for token/private-key/AWS-key patterns found no matches.
- No credentials are embedded in source, README or history. `gh auth` stores the maintainer credential outside the repository.
- No network service is exposed; the client only makes outbound HTTPS GETs to fixed hosts.

## 3. Third-party API terms — ACTION REQUIRED

### Open-Meteo — acceptable with attribution for non-commercial use

- Endpoint: `https://api.open-meteo.com/v1/forecast` (current `temperature_2m`). No key.
- Free plan limits: <10,000 calls/day, 5,000/hour, 600/minute; non-commercial use only.
- Data licence: CC BY 4.0 — attribution required. Attribution is given in README and now in the in-game item tooltip (`Weather data: Open-Meteo.com · Location: ipwho.is`).
- Default refresh is every 15 min (~96 calls/day while running), well inside the limit. Failures retry after 1 minute.
- Any commercial/ads/subscription fork must buy an appropriate Open-Meteo plan and retain attribution.

### IPWhois.io / ipwho.is — terms need review before public promotion

- Endpoint used: `https://ipwho.is/` (keyless), once per launch.
- Documentation/pricing: free endpoint is advertised as "No signup, no API key required", 1,000 requests/day per client IP, commercial use allowed.
- The IPWhois.io Terms of Service page, however, says under "User Obligations": "Register using a valid corporate or personal email" and describes personal/internal-business use. That wording is inconsistent with the no-signup promise.
- A fork or public release that is widely promoted could therefore face a policy question about access/registration. This is a terms risk, not a copyright/DMCA risk. Mitigation applied: **`autoLocate` defaults to false** and with null coordinates no IP-geolocation or weather request is sent at all; the user must explicitly opt in (or configure manual coordinates). The provider is isolated behind two private methods in `ClientWeatherService` and can be swapped in one file.
- Mitigation applied: auto-location is now opt-in and the default config sends no request. Before high-volume public promotion, either (a) re-check and document the free-endpoint terms with ipwho.is, or (b) replace the provider. Do not claim IPWhois.io endorses the project.

## 4. Privacy — LOW RISK, documented

- Only after auto-location is enabled does the client send its public IP implicitly to `ipwho.is`; reads only latitude/longitude/city from the response and ignores the returned IP. The default config (`autoLocate: false`, null coordinates) sends no IP-geolocation or weather request.
- Sends city-level coordinates (4-decimal rounding) to Open-Meteo; no account identifiers, no game player names, no UUIDs.
- No IP or geolocation response is persisted to config. The city name and real temperature are logged only at **DEBUG** level (`TideWeather refreshed real-world temperature: ... (City)`), disabled by default, not at INFO; a normal shared log does not expose them.
- Default configuration (`autoLocate: false`, null coordinates) sends no network request. **`autoLocate: false` is not an offline mode:** manual coordinates mode (`autoLocate: false` with latitude/longitude filled) sends only the weather request (including those coordinates) to Open-Meteo and removes only the IP geolocation request.
- README discloses all of the above.

## 5. Content and trademark — PASS

- README explicitly calls the project an unofficial addon and disclaims affiliation with Tide's authors, Mojang/Microsoft, NeoForge, IPWhois.io and Open-Meteo.
- No Mojang/Microsoft/NeoForge/Tide logos, names or icons are used to imply official status. The item icon is a recoloured derivative of Tide's MPL artwork and is credited.
- The repository does not include a Minecraft jar or modpack redistribution.

## 6. Remaining actions before switching the repository to public

1. IPWhois.io terms: auto-locate is now opt-in/default off (mitigation applied). Before high-volume public promotion, re-check the terms or swap provider; do not claim endorsement.
2. Confirm the Open-Meteo attribution/credit line is acceptable in the shipped jar (already added to item tooltip in this revision) and keep the non-commercial limit in mind for future builds.
3. Keep `LICENSE`, `TEMPLATE_LICENSE.txt` and `THIRD_PARTY_NOTICES.md` in the public tree; do not remove or rewrite the MPL notices when publishing releases.
4. Re-run this checklist after any new dependency or asset is added.

## 7. Network opt-in default update

As of 2026-12-25, `WeatherConfig.autoLocate` defaults to **false** and the generated default config has null coordinates. With that default the client sends **no** IP geolocation request and **no** weather request; `ClientWeatherService` stays idle. The user must explicitly set `"autoLocate": true` (and restart) to enable IP geolocation + weather, or fill manual `latitude`/`longitude` to enable only the weather request.

## 8. Release jar packaging check (2026-12-25)

Verified the repacked artifact `build/libs/tide_weather-0.1.0.jar` (37,626 bytes, SHA-256
`8FE4F6D3D64AD4BC9D641804AD3C494877465B1B220FE6D311FEAA367ECDDAC6`):

- 22 file entries, **no nested `.jar`/`.zip`**, **no `com/li64/tide` classes** and no original Tide
  Climate Gauge assets or Tide jar. The only Tide-namespace files are TideWeather's own recoloured
  HUD icon (`assets/tide/.../local_weather_gauge.png`) and additive tag
  (`data/tide/tags/item/informational.json`).
- Legal documents bundled in the jar and byte-identical to the repository copies:
  `META-INF/LICENSE` (MPL-2.0), `META-INF/TEMPLATE_LICENSE.txt` (MIT template notice),
  `META-INF/THIRD_PARTY_NOTICES.md`, and `META-INF/licenses/Tide-2/LICENSE.txt`.
- `META-INF/neoforge.mods.toml` declares `license="MPL-2.0"`, `displayURL` and `issueTrackerURL`
  point to the source repository, and the description carries Open-Meteo (CC BY 4.0) and ipwho.is
  attribution. The in-game tooltip carries the credit line.
- Compared with the tested build, the only changes are the four added legal files and the metadata
  fields above; compiled classes, textures, lang strings and data are unchanged.

The jar is built by `build.gradle`'s `processResources` block, so these files are included on every
subsequent build rather than only patched into one artifact.