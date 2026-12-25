package com.bronya.tideweather;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(TideWeather.MODID)
public class TideWeather {
    public static final String MODID = "tide_weather";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TideWeather(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("TideWeather initializing");
    }
}