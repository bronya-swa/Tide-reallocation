package com.bronya.tidereallocation;

import com.bronya.tidereallocation.weather.ClientWeatherService;
import com.li64.tide.Tide;
import com.li64.tide.registries.items.AbstractInformationalItem;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * An informational item in the same family as Tide's Climate Gauge.
 *
 * <p>Everything visible (tooltip, action-bar message, click sound and the HUD row) is
 * handled by Tide's {@link AbstractInformationalItem} / informational item pipeline.
 * This class only supplies the value: instead of Tide's world-generation climate noise
 * it returns the cached real-world temperature fetched by the client weather service.</p>
 */
public class LocalWeatherGaugeItem extends AbstractInformationalItem {
    // Raw protocol values returned by getResult() and decoded by parseResult().
    // The two methods may run on different sides/threads, so the value is a plain String.
    public static final String RESULT_LOCATING = "@locating";
    public static final String RESULT_FETCHING = "@fetching";
    public static final String RESULT_UNAVAILABLE = "@unavailable";

    public LocalWeatherGaugeItem(Properties properties) {
        super(properties,
                Component.translatable("item.tide_reallocation.local_weather_gauge.desc_0"),
                Component.translatable("item.tide_reallocation.local_weather_gauge.desc_1"),
                // Visible in-game attribution for the third-party weather/location data (see README).
                Component.translatable("item.tide_reallocation.local_weather_gauge.credit"));
    }

    /**
     * Called on the server thread by Tide's FishingInfoManager (every updatePeriod ticks)
     * and by the inherited right-click handler. It never performs network I/O; it only reads
     * the immutable snapshot maintained by the client weather worker.
     */
    @Override
    public String getResult(ServerLevel level, ServerPlayer player) {
        ClientWeatherService.WeatherSnapshot snapshot = ClientWeatherService.snapshot();
        return switch (snapshot.status()) {
            case READY -> formatTemperature(snapshot.temperatureCelsius());
            case LOCATING -> RESULT_LOCATING;
            case FETCHING -> RESULT_FETCHING;
            case UNAVAILABLE -> RESULT_UNAVAILABLE;
        };
    }

    /**
     * Converts the Celsius value to Tide's chosen display unit and keeps one decimal place,
     * matching the rounding used by Tide's Climate Gauge.
     */
    private static String formatTemperature(float celsius) {
        float value = useFahrenheit() ? celsius * 1.8f + 32.0f : celsius;
        float rounded = Math.round(value * 10.0f) / 10.0f;
        return Float.toString(rounded);
    }

    /**
     * Called where the raw value is turned into the displayed text. Numeric results get the
     * same Celsius/Fahrenheit suffix as Tide's Climate Gauge; non-numeric sentinel values
     * become readable status messages instead of throwing NumberFormatException.
     */
    @Override
    public Component parseResult(String result) {
        // Defensive branches: the value normally comes from our own getResult(), but a null or
        // malformed value must never crash Tide's client-side packet handler with an NPE/NFE.
        if (result == null || RESULT_UNAVAILABLE.equals(result)) {
            return Component.translatable("message.tide_reallocation.unavailable");
        }
        if (RESULT_LOCATING.equals(result)) return Component.translatable("message.tide_reallocation.locating");
        if (RESULT_FETCHING.equals(result)) return Component.translatable("message.tide_reallocation.fetching");

        try {
            return Component.literal(Float.parseFloat(result) + (useFahrenheit() ? "°F" : "°C"));
        } catch (NumberFormatException malformedValue) {
            return Component.translatable("message.tide_reallocation.unavailable");
        }
    }

    /**
     * Reuse Tide's existing journal temperature-unit setting so both gauges display the
     * same unit. Guard against early calls before Tide has initialised its config.
     */
    private static boolean useFahrenheit() {
        return Tide.CLIENT_CONFIG != null && Tide.CLIENT_CONFIG.journal != null && Tide.CLIENT_CONFIG.journal.useFahrenheit;
    }

    /** Same refresh period as Tide's Climate Gauge: 5 ticks (about 0.25 s at 20 TPS). */
    @Override
    public int updatePeriod() {
        return 5;
    }
}