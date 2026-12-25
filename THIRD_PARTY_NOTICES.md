# Third-Party Notices

## Tide 2.1.1

- Status: runtime/compile dependency only. **The Tide jar is not bundled or redistributed in this repository** (removed from history on 2026-12-25). For local builds place the upstream jar at `libs/tide-neoforge-1.21.1-2.1.1.jar`; that path is git-ignored.
- Project: [Tide-2](https://github.com/Lightning-64/Tide-2)
- Author: **Lightning64** (from the jar's `META-INF/neoforge.mods.toml`), with Tide-2 contributors
- Source code: [Tide-2 at commit 8775eca](https://github.com/Lightning-64/Tide-2/tree/8775eca487d8abe63e7331e832c5ac3d035836aa) (`main` snapshot checked 2026-12-25; the repository has no tagged 2.1.1 release)
- License: Mozilla Public License 2.0 (MPL-2.0)
  - Full MPL-2.0 text: [`LICENSE`](LICENSE) (project also uses MPL-2.0)
  - Preserved copy of Tide's upstream `LICENSE.txt`: [`licenses/Tide-2/LICENSE.txt`](licenses/Tide-2/LICENSE.txt)
  - Upstream license file: https://github.com/Lightning-64/Tide-2/blob/main/LICENSE.txt
- SHA-256 of the upstream 2.1.1 jar used for local verification (not included in the repository): `F7C4592C593901CF14DE8FC24E9252FD1A959E6559964CE128BC8E2C8660C8CA`
- No standalone copyright line was found in the jar metadata or upstream `LICENSE.txt`; the author metadata and the MPL-2.0 license text are retained above unmodified.

TideWeather is an unofficial addon. It is not affiliated with or endorsed by the Tide authors.

### Tide API usage

TideWeather uses Tide's public informational-item API and item tag (`AbstractInformationalItem`,
`InformationalItem`, `Tide.CLIENT_CONFIG`, `tide:informational`, creative tab `tide:tide`).
No Tide Java source was copied into this project and no Tide classes are modified at runtime
(no Mixin/reflection).

### Modified artwork (derived from Tide)

The following files in TideWeather are **modified versions** of Tide's Climate Gauge artwork
(Tide-2, MPL-2.0). They were recoloured by the TideWeather author (red liquid → blue); this
provenance is also stated in `README.md` and the project description.

| TideWeather file (modified) | Original Tide file |
| --- | --- |
| `src/main/resources/assets/tide_weather/textures/item/local_weather_gauge.png` | `assets/tide/textures/item/climate_gauge.png` |
| `src/main/resources/assets/tide/textures/gui/info_icons/local_weather_gauge.png` | `assets/tide/textures/gui/info_icons/climate_gauge.png` |

The modified artwork remains under MPL-2.0, the same license as Tide-2 and TideWeather.
TideWeather is distributed under MPL-2.0 as well.