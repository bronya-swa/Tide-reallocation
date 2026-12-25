package com.bronya.tideweather;

import com.bronya.tideweather.client.TideWeatherConfigScreen;
import com.bronya.tideweather.weather.ClientWeatherService;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * TideWeather is a client-only addon for Tide. It registers one informational item and
 * starts the background real-world weather fetcher used by that item.
 */
@Mod(value = TideWeather.MODID, dist = Dist.CLIENT)
public class TideWeather {
    public static final String MODID = "tide_weather";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** Items registered under the tide_weather namespace. */
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /** Real-world temperature gauge; the icon used by Tide's HUD is in assets/tide/... */
    public static final DeferredItem<Item> LOCAL_WEATHER_GAUGE = ITEMS.registerItem(
            "local_weather_gauge",
            LocalWeatherGaugeItem::new,
            new Item.Properties()
    );

    /** Tide registers its creative tab as tide:tide. We add our item there if present. */
    private static final ResourceKey<CreativeModeTab> TIDE_CREATIVE_TAB = ResourceKey.create(
            Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath("tide", "tide")
    );

    public TideWeather(IEventBus modEventBus, ModContainer modContainer) {
        ITEMS.register(modEventBus);
        modEventBus.addListener(this::addToCreativeTab);
        ClientWeatherService.start();
        // Shows up as the Config button for TideWeather in Options > Mods.
        modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                (minecraft, parent) -> new TideWeatherConfigScreen(parent));
        LOGGER.info("TideWeather loaded");
    }

    private void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(TIDE_CREATIVE_TAB)) {
            event.accept(LOCAL_WEATHER_GAUGE.get());
        }
    }
}