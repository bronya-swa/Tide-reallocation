package com.bronya.tidereallocation.weather;

import com.bronya.tidereallocation.TideReallocation;
import com.bronya.tidereallocation.config.WeatherConfig;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Client-side service that fetches the player's approximate real-world location
 * and the current outdoor temperature.
 *
 * <p>The service owns one daemon worker thread. It never blocks the render thread and it
 * only performs network I/O from the worker thread; game code reads the immutable
 * {@link #snapshot()} instead.</p>
 *
 * <p><strong>Network access is opt-in.</strong> {@link WeatherConfig#autoLocate} defaults to
 * false; with no manual coordinates the service makes no IP-geolocation or weather request and
 * remains idle. The user must enable auto-locate or supply coordinates in the config file or in\n * the in-game settings screen.</p>
 *
 * <p>This is intentionally a client-only singleton: single-player worlds use an integrated
 * server in the same JVM, so Tide's server-side {@code InformationalItem.getResult} can read
 * this static snapshot directly without a custom network packet.</p>
 */
public final class ClientWeatherService {
    /** FreeIPAPI free endpoint; returns approximate city-level coordinates for the caller IP. */
    private static final String GEOLOCATION_URL = "https://free.freeipapi.com/api/v1/json/";
    /** Free weather endpoint (no API key). %s values are latitude and longitude. */
    private static final String WEATHER_URL_FORMAT =
            "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m&temperature_unit=celsius&timezone=auto";
    private static final String USER_AGENT =
            "Tide-reallocation/0.1.0 (+https://github.com/bronya-swa/Tide-reallocation)";

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(6);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final int MIN_REFRESH_MINUTES = 1;
    private static final int MAX_REFRESH_MINUTES = 1440;
    private static final long RETRY_DELAY_MINUTES = 1;
    /** Maximum number of automatic retries after a failed attempt; reapplying settings resets it. */
    private static final int MAX_RETRY_ATTEMPTS = 20;
    /** Upper bound for a single provider JSON response; the two actual payloads are tiny. */
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            // Never follow redirects: requests may only go to the two documented HTTPS hosts.
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    /** One daemon thread so an in-flight request can never keep the game process alive. */
    private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "tide-weather-network");
        thread.setDaemon(true);
        return thread;
    });

    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static final AtomicReference<WeatherSnapshot> SNAPSHOT =
            new AtomicReference<>(WeatherSnapshot.unavailable());

    /** Guards config/generation/snapshot hand-offs between the client and network threads. */
    private static final Object STATE_LOCK = new Object();
    /** Incremented whenever settings change; stale in-flight refreshes are ignored. */
    private static final AtomicLong GENERATION = new AtomicLong();

    private static volatile WeatherConfig config;
    private static volatile Double latitude;
    private static volatile Double longitude;
    /** Pending scheduled refresh, cancelled when settings change. */
    private static volatile ScheduledFuture<?> scheduledRefresh;
    /** Consecutive retries since the last success or settings change; guarded by STATE_LOCK. */
    private static int retryCount;

    private ClientWeatherService() {
        // Utility class.
    }

    /** Lifecycle of the weather value shown by the item. */
    public enum Status {
        /** Resolving the approximate location from the public IP. */
        LOCATING,
        /** Location is known; waiting for the weather service response. */
        FETCHING,
        /** A valid temperature is available. */
        READY,
        /** No value has been fetched yet (invalid config or network failure). */
        UNAVAILABLE
    }

    /**
     * Immutable snapshot read by the game thread. {@code temperatureCelsius} is only
     * meaningful when {@code status == READY}.
     */
    public record WeatherSnapshot(Status status, float temperatureCelsius) {
        public static WeatherSnapshot locating() {
            return new WeatherSnapshot(Status.LOCATING, Float.NaN);
        }

        public static WeatherSnapshot fetching() {
            return new WeatherSnapshot(Status.FETCHING, Float.NaN);
        }

        public static WeatherSnapshot unavailable() {
            return new WeatherSnapshot(Status.UNAVAILABLE, Float.NaN);
        }
    }

    /** Thread-safe, non-blocking read of the latest value. */
    public static WeatherSnapshot snapshot() {
        return SNAPSHOT.get();
    }

    /** Starts the background refresh loop. Safe to call more than once. */
    public static void start() {
        if (!STARTED.compareAndSet(false, true)) return;

        try {
            WeatherConfig loaded = WeatherConfig.loadOrCreate();
            TideReallocation.LOGGER.info(
                    "Tide-reallocation weather service started (autoLocate={}, refreshMinutes={})",
                    loaded.autoLocate, loaded.refreshMinutes
            );
            // Run the blocking HTTP work on our own daemon thread, never on the client thread.
            applyConfig(loaded);
        } catch (Throwable throwable) {
            TideReallocation.LOGGER.error("Tide-reallocation could not start the weather service", throwable);
            SNAPSHOT.set(WeatherSnapshot.unavailable());
        }
    }

    /**
     * Applies settings edited in the in-game settings screen without restarting Minecraft.
     *
     * <p>Changes are handed over to the background worker safely: any queued refresh is
     * cancelled, cached coordinates are discarded, and results from an in-flight refresh using
     * the previous settings are ignored. A new refresh starts immediately if the new settings
     * contain a location source; otherwise the service becomes idle and sends no request.</p>
     *
     * @param newConfig validated settings already saved to disk
     */
    public static void applyConfig(WeatherConfig newConfig) {
        if (newConfig == null) return;

        long generation;
        boolean hasLocationSource;
        synchronized (STATE_LOCK) {
            config = newConfig;
            generation = GENERATION.incrementAndGet();
            retryCount = 0;
            ScheduledFuture<?> pending = scheduledRefresh;
            if (pending != null) pending.cancel(false);
            scheduledRefresh = null;

            // Coordinates resolved under the previous settings must not be reused.
            latitude = null;
            longitude = null;

            hasLocationSource = newConfig.autoLocate
                    || isValidCoordinates(newConfig.latitude, newConfig.longitude);
            if (!hasLocationSource) {
                SNAPSHOT.set(WeatherSnapshot.unavailable());
            } else {
                // IP geolocation starts with LOCATING; manual coordinates go straight to FETCHING.
                SNAPSHOT.set(newConfig.autoLocate ? WeatherSnapshot.locating() : WeatherSnapshot.fetching());
            }
        }

        if (!hasLocationSource) {
            TideReallocation.LOGGER.info(
                    "Tide-reallocation is idle: no network requests are sent. Enable auto-locate or enter manual coordinates in the settings to start."
            );
            return;
        }

        TideReallocation.LOGGER.info(
                "Tide-reallocation applying settings (autoLocate={}, refreshMinutes={})",
                newConfig.autoLocate, newConfig.refreshMinutes
        );
        EXECUTOR.execute(() -> refreshNow(generation));
    }

    /**
     * One refresh attempt. On failure the previous READY value (if any) is kept so the
     * HUD does not flicker; if there was no value yet, the status becomes UNAVAILABLE.
     *
     * @param generation the settings generation this task was started for
     */
    private static void refreshNow(long generation) {
        if (generation != GENERATION.get()) return;
        WeatherConfig activeConfig = config;
        if (activeConfig == null) return;

        boolean success = false;
        try {
            Double lat = latitude;
            Double lon = longitude;

            if (!isValidCoordinates(lat, lon)) {
                // No resolved location in memory yet: resolve one only when the user opted in.
                if (activeConfig.autoLocate) {
                    synchronized (STATE_LOCK) {
                        if (generation != GENERATION.get()) return;
                        if (SNAPSHOT.get().status() != Status.READY) {
                            SNAPSHOT.set(WeatherSnapshot.locating());
                        }
                    }
                    GeoPoint point = locate();
                    lat = point.latitude();
                    lon = point.longitude();
                    synchronized (STATE_LOCK) {
                        if (generation != GENERATION.get()) return;
                        latitude = lat;
                        longitude = lon;
                    }
                } else if (isValidCoordinates(activeConfig.latitude, activeConfig.longitude)) {
                    lat = activeConfig.latitude;
                    lon = activeConfig.longitude;
                    synchronized (STATE_LOCK) {
                        if (generation != GENERATION.get()) return;
                        latitude = lat;
                        longitude = lon;
                    }
                } else {
                    // Normally handled in applyConfig; defensive fallback for a corrupt config.
                    synchronized (STATE_LOCK) {
                        if (generation == GENERATION.get()) {
                            SNAPSHOT.set(WeatherSnapshot.unavailable());
                        }
                    }
                    return;
                }
            }

            synchronized (STATE_LOCK) {
                if (generation != GENERATION.get()) return;
                if (SNAPSHOT.get().status() != Status.READY) {
                    SNAPSHOT.set(WeatherSnapshot.fetching());
                }
            }

            float temperature = fetchTemperature(lat, lon);
            synchronized (STATE_LOCK) {
                // A settings change while the HTTP request was in flight: drop this result.
                if (generation != GENERATION.get()) return;
                SNAPSHOT.set(new WeatherSnapshot(Status.READY, temperature));
                success = true;
            }
            // Success logging is deliberately generic at every level: city names, coordinates and
            // real temperatures could reveal a player's approximate location in shared logs.
            TideReallocation.LOGGER.debug("Tide-reallocation weather refresh succeeded");
        } catch (Exception exception) {
            boolean reportFailure = false;
            synchronized (STATE_LOCK) {
                if (generation == GENERATION.get()) {
                    reportFailure = true;
                    if (SNAPSHOT.get().status() != Status.READY) {
                        SNAPSHOT.set(WeatherSnapshot.unavailable());
                    }
                }
            }
            // Log outside STATE_LOCK so a slow logging backend cannot block applyConfig/UI calls.
            if (reportFailure) {
                TideReallocation.LOGGER.warn("Tide-reallocation weather update failed: {}", exception.toString());
            }
        } finally {
            boolean retryLimitReached = false;
            synchronized (STATE_LOCK) {
                if (generation == GENERATION.get()) {
                    WeatherConfig currentConfig = config;
                    // Only reschedule when a location source is configured. With the defaults
                    // (autoLocate=false and no manual coordinates) the service stays idle and
                    // sends no further network requests.
                    boolean hasLocationSource = currentConfig != null
                            && (currentConfig.autoLocate
                                || isValidCoordinates(currentConfig.latitude, currentConfig.longitude));
                    if (hasLocationSource) {
                        if (success) {
                            retryCount = 0;
                            int refreshMinutes = currentConfig.refreshMinutes;
                            long delayMinutes = Math.max(MIN_REFRESH_MINUTES, Math.min(MAX_REFRESH_MINUTES, refreshMinutes));
                            scheduledRefresh = EXECUTOR.schedule(
                                    () -> refreshNow(generation), delayMinutes, TimeUnit.MINUTES
                            );
                        } else if (retryCount < MAX_RETRY_ATTEMPTS) {
                            retryCount++;
                            scheduledRefresh = EXECUTOR.schedule(
                                    () -> refreshNow(generation), RETRY_DELAY_MINUTES, TimeUnit.MINUTES
                            );
                        } else {
                            // Do not reschedule after the retry budget is exhausted. Reapplying
                            // settings (which resets retryCount) or restarting is required.
                            scheduledRefresh = null;
                            retryLimitReached = true;
                        }
                    }
                }
            }
            if (retryLimitReached) {
                TideReallocation.LOGGER.warn(
                        "Tide-reallocation weather updates stopped after {} failed retry attempts; reapply settings to try again",
                        MAX_RETRY_ATTEMPTS
                );
            }
        }
    }
    /**
     * Resolves approximate coordinates from the public IP.
     * Only latitude/longitude are kept in memory; the IP address, city name and all other
     * response fields are deliberately ignored so they can never reach logs or saved state.
     */
    private static GeoPoint locate() throws IOException, InterruptedException {
        JsonObject json = fetchJson(GEOLOCATION_URL);

        // FreeIPAPI's /api/v1/ response has numeric latitude/longitude and string cityName.
        double lat = requiredDouble(json, "latitude");
        double lon = requiredDouble(json, "longitude");
        if (!isValidCoordinates(lat, lon)) {
            throw new IOException("FreeIPAPI returned invalid coordinates");
        }
        return new GeoPoint(lat, lon);
    }

    /** Fetches the current 2 m air temperature in degrees Celsius from Open-Meteo. */
    private static float fetchTemperature(double lat, double lon) throws IOException, InterruptedException {
        String url = String.format(Locale.ROOT, WEATHER_URL_FORMAT, lat, lon);
        JsonObject root = fetchJson(url);
        JsonObject current = root.getAsJsonObject("current");
        if (current == null) {
            throw new IOException("Open-Meteo response has no 'current' object");
        }

        JsonElement temperatureElement = current.get("temperature_2m");
        if (temperatureElement == null || temperatureElement.isJsonNull()) {
            throw new IOException("Open-Meteo response has no current temperature_2m");
        }

        double temperature = temperatureElement.getAsDouble();
        // Sanity range: reject obviously broken payloads rather than displaying them.
        if (!Double.isFinite(temperature) || temperature < -120.0 || temperature > 60.0) {
            throw new IOException("Open-Meteo returned an out-of-range temperature: " + temperature);
        }
        return (float) temperature;
    }

    /**
     * Small JSON-over-HTTP helper with a short timeout, a bounded response body and a strict
     * JSON content-type check. Redirects are disabled on the shared {@link #HTTP} client.
     */
    private static JsonObject fetchJson(String url) throws IOException, InterruptedException {
        URI uri = URI.create(url);
        String host = uri.getHost();
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .GET()
                .build();

        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("HTTP " + response.statusCode() + " from " + host);
            }

            String contentType = response.headers().firstValue("Content-Type").orElse("");
            int parameterStart = contentType.indexOf(';');
            if (parameterStart >= 0) contentType = contentType.substring(0, parameterStart);
            if (!"application/json".equalsIgnoreCase(contentType.trim())) {
                throw new IOException("Unexpected Content-Type from " + host);
            }

            byte[] bytes = body.readNBytes(MAX_RESPONSE_BYTES + 1);
            if (bytes.length > MAX_RESPONSE_BYTES) {
                throw new IOException("Response body exceeds " + MAX_RESPONSE_BYTES + " bytes from " + host);
            }

            try {
                JsonElement parsed = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
                if (!parsed.isJsonObject()) {
                    throw new IOException("JSON root is not an object from " + host);
                }
                return parsed.getAsJsonObject();
            } catch (RuntimeException parseError) {
                throw new IOException("Invalid JSON from " + host, parseError);
            }
        }
    }

    private static double requiredDouble(JsonObject object, String field) throws IOException {
        JsonElement element = object.get(field);
        if (element == null || element.isJsonNull()) {
            throw new IOException("Missing field '" + field + "' in response");
        }
        try {
            return element.getAsDouble();
        } catch (RuntimeException error) {
            throw new IOException("Field '" + field + "' is not numeric", error);
        }
    }

    /** Validates latitude/longitude, allowing null to mean "not set". */
    private static boolean isValidCoordinates(Double lat, Double lon) {
        return lat != null && lon != null
                && Double.isFinite(lat) && Double.isFinite(lon)
                && lat >= -90.0 && lat <= 90.0
                && lon >= -180.0 && lon <= 180.0;
    }

    private record GeoPoint(double latitude, double longitude) {
    }
}