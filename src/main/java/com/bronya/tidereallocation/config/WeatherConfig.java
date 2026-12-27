package com.bronya.tidereallocation.config;

import com.bronya.tidereallocation.TideReallocation;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Tiny JSON config for the client weather service.
 *
 * <p>File location: {@code <game>/config/tide_reallocation-client.json}. This class deliberately
 * uses Gson directly instead of the NeoForge config system so the few user-facing options
 * remain easy to inspect and edit by hand. The in-game settings screen edits this same file via
 * {@link #save(WeatherConfig)} and applies changes immediately.</p>
 */
public final class WeatherConfig {
    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .serializeNulls()
            .disableHtmlEscaping()
            .create();

    /**
     * Opt in to resolving the user's approximate location from their public IP at startup.
     *
     * <p>Defaults to <strong>false</strong>. While false (and with no manual coordinates) the
     * client sends no IP-geolocation or weather request at all. Set this to true to enable both
     * the IP geolocation request and the weather request, or leave it false and provide manual
     * latitude/longitude below for weather-only requests. Saving from the in-game settings screen
     * applies immediately; hand edits to the file are read at client startup (restart the game).</p>
     */
    public boolean autoLocate = false;

    /** Manual latitude in degrees (-90..90). Only used when {@link #autoLocate} is false. */
    public Double latitude = null;

    /** Manual longitude in degrees (-180..180). Only used when {@link #autoLocate} is false. */
    public Double longitude = null;

    /** How often to re-fetch the temperature, in minutes (clamped to 1..1440). */
    public int refreshMinutes = 15;

    /** Creates a copy holding the built-in defaults. */
    public WeatherConfig() {
    }

    public static WeatherConfig loadOrCreate() {
        Path path = configPath();
        try {
            if (Files.notExists(path)) {
                WeatherConfig defaults = new WeatherConfig();
                save(path, defaults);
                TideReallocation.LOGGER.info("Created default Tide-reallocation config at {}", path);
                return defaults;
            }

            String json = Files.readString(path, StandardCharsets.UTF_8);
            WeatherConfig loaded = GSON.fromJson(json, WeatherConfig.class);
            if (loaded == null) loaded = new WeatherConfig();
            loaded.normalize();
            return loaded;
        } catch (Exception exception) {
            TideReallocation.LOGGER.warn("Could not read {}; using built-in defaults: {}",
                    path, exception.toString());
            return new WeatherConfig();
        }
    }

    /**
     * Saves the supplied settings to the standard config file. The object is normalized first.
     * Used by the in-game settings screen before the live weather service is reconfigured.
     *
     * @return true on success; false when the file could not be written (a warning is logged)
     */
    public static boolean save(WeatherConfig config) {
        try {
            config.normalize();
            save(configPath(), config);
            return true;
        } catch (Exception exception) {
            TideReallocation.LOGGER.warn("Could not save Tide-reallocation config to {}: {}",
                    configPath(), exception.toString());
            return false;
        }
    }

    private static void save(Path path, WeatherConfig config) throws IOException {
        Files.createDirectories(path.getParent());
        Files.writeString(path, GSON.toJson(config), StandardCharsets.UTF_8);
    }

    private void normalize() {
        if (refreshMinutes < 1) refreshMinutes = 1;
        if (refreshMinutes > 1440) refreshMinutes = 1440;

        // Gson turns out-of-range JSON numbers such as 1e400 into Infinity. Non-finite values
        // cannot be formatted as decimal input text, so treat them as "not set" instead of
        // letting the settings screen fail partway through init(). Finite out-of-range values
        // are kept so the screen can show them and reject them with a range error on save.
        latitude = finiteOrNull(latitude);
        longitude = finiteOrNull(longitude);
    }

    private static Double finiteOrNull(Double value) {
        return value != null && Double.isFinite(value) ? value : null;
    }

    public static Path configPath() {
        return FMLPaths.CONFIGDIR.get().resolve("tide_reallocation-client.json");
    }
}