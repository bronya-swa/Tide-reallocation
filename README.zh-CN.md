# Tide-reallocation

[English](README.md) | 简体中文

Tide-reallocation 是一个面向 Minecraft 1.21.1 的**非官方、仅客户端** NeoForge 附属 mod，依赖 [Tide](https://github.com/Lightning-64/Tide-2)。

它新增一件与 Tide「气候测量仪」同类的信息物品——**现实气温计**（`tide_reallocation:local_weather_gauge`）。
物品完整复用 Tide 的信息物品 GUI 和物品逻辑（tooltip、右键动作栏、音效、HUD 刷新方式），仅温度数值来源不同：显示玩家所在位置的现实世界气温。

## 环境要求

- Java 21
- Minecraft 1.21.1
- NeoForge 21.1.268
- Tide 2.1.1（MPL-2.0），单独安装在 Minecraft 中；本地构建时请把 `tide-neoforge-1.21.1-2.1.1.jar` 放入 `libs/`（被 git 忽略，不随仓库分发）

适用范围：本机单人客户端（集成服务器）。不支持专用服务器，也不支持未安装本 mod 的多人客户端。

## 工作原理

- `LocalWeatherGaugeItem` 继承 Tide 的 `AbstractInformationalItem`。tooltip、右键动作栏提示、点击音效、HUD 行和刷新周期均为 Tide 既有行为。物品通过 `tide:informational` 物品标签加入 Tide 的信息物品体系，并加入 Tide 的创造模式标签页。
- `ClientWeatherService` 只运行一个守护后台线程。**默认处于空闲状态，不会发送任何网络请求**：`autoLocate` 默认 `false`，`latitude`/`longitude` 为 `null`。只有用户开启自动定位（在游戏内设置界面的模组列表 → Tide-reallocation → Config 中打开，或编辑配置文件后重启游戏）后，才会通过 FreeIPAPI 获取大致位置，再从 Open-Meteo（`api.open-meteo.com`，无需 API Key）获取当前 2 米气温，之后每 `refreshMinutes`（默认 15 分钟）刷新一次；游戏内保存会立即生效并立即开始新的请求；也可以保持 `autoLocate` 为 `false` 并填写手动经纬度，此时只会发起天气请求。请求失败后每分钟重试一次，连续最多重试 20 次；仍失败则停止自动更新，直到重新应用设置或重启游戏，并保留上次成功值。
- 客户端与集成服务器共用同一 JVM，因此物品通过线程安全的内存快照读取最新缓存值；渲染线程/服务端线程上不会执行网络请求。
- 温度单位沿用 Tide 自己的 `useFahrenheit` 客户端设置。
- HUD 图标路径遵循 Tide 写死的 `assets/tide/textures/gui/info_icons/<物品路径>.png` 规则；物品贴图位于 `assets/tide_reallocation/textures/item/`。

## 合成

现实气温计使用无序合成：

- Tide 的**气候测量仪**（`tide:climate_gauge`）
- 1 × 指南针
- 1 × 蓝色染料

玩家拥有气候测量仪后，配方书会自动解锁该配方。也可从 Tide 创造模式标签页获取，或使用 `/give @s tide_reallocation:local_weather_gauge`。

## 配置

在模组列表中选择 **Tide-reallocation**，点击 **Config** 即可在游戏内编辑设置。点击 **Save & Apply** 会写入下面同一份 JSON 文件并**立即应用**（无需重启）：开启自动定位会立即发起 FreeIPAPI 定位和天气请求；填写手动经纬度会发起天气请求；关闭自动定位并把经纬度都留空则保持空闲、不发送请求。

文件：`config/tide_reallocation-client.json`（首次启动时创建）。

```json
{
  "autoLocate": false,
  "latitude": null,
  "longitude": null,
  "refreshMinutes": 15
}
```

- `autoLocate`（**默认 `false`**）：设为 `true` 才会在启动时发起 IP 定位和天气请求。为 `false` 且未填写手动经纬度时，不会发送任何请求。
- **仅把 `autoLocate` 设为 `false` 并不等于完全离线。** 如果填写了有效的手动 `latitude`/`longitude`，这些坐标仍会发给 Open-Meteo 用于天气请求；只有 `autoLocate` 为 `false` 且两个坐标都为 `null`/无效时，才完全不发送网络请求。
- `latitude` / `longitude`：`autoLocate` 为 `false` 时填写这两个值即可手动固定位置；此时只会发起天气请求（不发起 IP 定位）。
- `refreshMinutes`：天气刷新间隔，限制在 1–1440 分钟。
- 在游戏内设置界面保存会立即生效。若手动编辑此文件，正在运行的游戏要到重启后才会读取（客户端启动时只读取一次）。
- 配置文件按不可信输入校验：`refreshMinutes` 会被限制在 1–1440；非有限坐标（例如 JSON 数字 `1e400`，解析后为 `Infinity`）会被视为未设置（`null`）；有限的越界坐标仍会显示在设置界面中，但保存时会被范围校验拒绝。若 JSON 完全无法读取，则使用内置默认值并在日志中记录一条警告。

## 外部 API 与署名

Tide-reallocation 可能从客户端访问以下两个第三方 HTTPS 服务，**没有后端、没有 API Key、没有遥测**；这是它的全部外部 API。**在默认配置（`autoLocate: false`、经纬度为 `null`）下不会访问任何服务；只有开启自动定位或填写手动经纬度后，才会发起下表所述的请求。** 注意：`autoLocate: false` 只会关闭 IP 定位，不会阻止已填写手动坐标向 Open-Meteo 发送天气请求。**

| 服务 | 请求 | 频率 | 发出内容 | 保留内容 |
| --- | --- | --- | --- | --- |
| [FreeIPAPI](https://freeipapi.com/) | `GET https://free.freeipapi.com/api/v1/json/` | 仅在用户设置 `autoLocate: true` 后：每次启动一次；失败后每分钟重试，最多连续 20 次 | 无请求参数/正文；服务器必然会看到请求来源 IP | 仅读取响应中的 `latitude`、`longitude`；`ipAddress`、`cityName` 等其余字段被忽略，不会保存或记录 |
| [Open-Meteo](https://open-meteo.com/) | `GET https://api.open-meteo.com/v1/forecast?...&current=temperature_2m&temperature_unit=celsius&timezone=auto` | 在 `autoLocate: true` 或有效手动经纬度配置后：启动时一次，之后每 `refreshMinutes`（默认 15 分钟）；失败后每分钟重试，最多连续 20 次 | 保留 4 位小数的经纬度和固定查询参数；UA 为 `Tide-reallocation/0.1.1` | 当前 `temperature_2m`（°C） |

**署名与服务条款**

- **天气数据由 [Open-Meteo.com](https://open-meteo.com/) 提供。** Open-Meteo 数据采用 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 许可，必须署名；免费 API 仅限非商业使用，且需低于每日 10,000 次、每小时 5,000 次、每分钟 600 次。Tide-reallocation 是免费的、非商业的开源项目，启用后运行期间约每 15 分钟请求 1 次。详见 [Open-Meteo 使用条款](https://open-meteo.com/en/terms)。商业分支或含广告的构建必须自行安排 API 套餐并保留署名。
- **大致 IP 定位由 [FreeIPAPI](https://freeipapi.com/) 提供**，其[数据来源页](https://freeipapi.com/data-sources)列出了 [DB-IP](https://db-ip.com/)。FreeIPAPI 的 [API 文档](https://freeipapi.com/docs/api-reference/get-ip-info)说明免费端点无需账号或 API Key（每 10 秒 10 次，上限每分钟 60 次）；另见其[使用条款](https://freeipapi.com/terms)。其[隐私政策](https://freeipapi.com/privacy)称 API 请求日志可能用于监控、性能与调试。**IP Geolocation by DB-IP** 依据 [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) 授权，本项目在 README 与游戏内 tooltip 中署名；FreeIPAPI 与 DB-IP 均未为本项目背书。
- 游戏内物品 tooltip 包含简短署名行：`Weather data: Open-Meteo.com · Location: FreeIPAPI.com / DB-IP`（中文界面为“天气数据：Open-Meteo.com · 定位：FreeIPAPI.com / DB-IP”）。
- 本仓库不重新分发天气或位置数据。

**隐私说明：** 默认 `autoLocate` 为 `false` 且未填经纬度，因此不会发送任何网络请求。只有你主动把 `"autoLocate"` 设为 `true` 后，Tide-reallocation 才会向 FreeIPAPI 发起请求；位置是大致位置（城市级，由公网 IP 推导，不是 GPS）。FreeIPAPI 返回的 `ipAddress`、`cityName` 等非必要字段会被忽略，不会写入配置文件或日志。成功日志（包括 DEBUG 级别）只记录通用状态，不包含城市名或真实温度。若想完全避免 IP 定位请求但仍显示气温，可保持 `autoLocate` 为 `false` 并填写手动 `latitude`/`longitude`（此时只向 Open-Meteo 发起天气请求）。

渲染线程上不会执行网络请求。HTTP 连接超时 6 秒、请求超时 10 秒；单个响应体最多读取 64 KiB，只接受 `application/json`，且不跟随重定向。请求/解析异常都会被捕获；此时物品显示简短状态文字，或保留上次成功的数值。自动重试最多连续 20 次；仍失败则停止自动更新，重新应用设置或重启游戏可重新开始。

开启功能或填写手动经纬度后需要联网。天气来自第三方服务，可能不可用或不准确；此时物品会显示状态提示而非温度。本项目与 Tide 作者、Mojang/Microsoft、NeoForge、FreeIPAPI、DB-IP 或 Open-Meteo 均无关联，也未获其背书。

## 构建

```cmd
gradlew.bat build
```

mod jar 输出到 `build/libs/`。`gradlew.bat runClient` 可启动开发客户端（需要 Tide 通过 `build.gradle` 的 `localRuntime` 依赖可用）。

## 更新日志

版本历史与 v0.1.1 的更新内容见 [CHANGELOG.md](CHANGELOG.md)。

## 许可证

本项目代码采用 Mozilla Public License 2.0（MPL-2.0），见 `LICENSE`。
Tide-2 由其作者以 MPL-2.0 许可开发。NeoForge MDK 模板声明保留在 `TEMPLATE_LICENSE.txt` 中。Tide 归属说明与改色贴图来源见 `THIRD_PARTY_NOTICES.md`。

分发的 `tide_reallocation-0.1.1.jar` 还在 `META-INF/` 内附带了 `LICENSE`、`TEMPLATE_LICENSE.txt`、`THIRD_PARTY_NOTICES.md` 和 `licenses/Tide-2/LICENSE.txt` 的副本；mod 元数据也声明了 `license="MPL-2.0"` 并给出源码仓库链接。

开放前检查记录见 [OPEN_SOURCE_ASSESSMENT.md](OPEN_SOURCE_ASSESSMENT.md)。