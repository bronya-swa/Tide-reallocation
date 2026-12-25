# TideWeather

An unofficial, client-side NeoForge addon for [Tide](https://github.com/Lightning-64/Tide-2) on Minecraft 1.21.1.

TideWeather adds an informational item in Tide's style that displays the real-world local temperature.
The weather reading is fetched on the client and shown through Tide's existing informational-item GUI flow.

## Status

Early development scaffold. The informational item and weather client are not implemented yet.

## Requirements

- Java 21
- Minecraft 1.21.1
- NeoForge 21.1.268
- Tide 2.1.1 (runtime dependency, MPL-2.0)

The intended scope is the local single-player client (integrated server). Dedicated servers are not supported.

## Development

Build the mod:

```cmd
gradlew.bat build
```

Launch the development client:

```cmd
gradlew.bat runClient
```

The generated mod jar is written to `build/libs/`.

## License

This project's own code is licensed under the Mozilla Public License 2.0 (MPL-2.0); see `LICENSE`.
Tide-2 is developed by its authors and licensed under MPL-2.0. This is an unofficial addon and is not affiliated with or endorsed by the Tide authors.
The NeoForge MDK template notice is preserved in `TEMPLATE_LICENSE.txt`.