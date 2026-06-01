package com.dwellers.mod;

import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.registration.ModCreativeTab;
import com.dwellers.mod.registration.ModEntities;
import com.dwellers.mod.registration.ModItems;
import com.dwellers.mod.registration.ModSounds;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig.Type;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DwellersMod.MOD_ID)
public class DwellersMod {
    public static final String MOD_ID = "the_dwellers";
    public static final Logger LOGGER = LoggerFactory.getLogger(DwellersMod.class);

    public DwellersMod() {
        ModLoadingContext.get().registerConfig(Type.COMMON, ModConfig.SPEC);

        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntities.ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);
        ModCreativeTab.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::addCreative);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.FRANCISCO_SPAWN_EGG.get());
            event.accept(ModItems.KAUAN_SPAWN_EGG.get());
            event.accept(ModItems.ENZO_SPAWN_EGG.get());
        }
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModEntities::registerSpawnPlacements);
    }
}
