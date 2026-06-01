package com.dwellers.mod.registration;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.entity.EnzoDwellerEntity;
import com.dwellers.mod.entity.FranciscoDwellerEntity;
import com.dwellers.mod.entity.KauanDwellerEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = DwellersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DwellersMod.MOD_ID);

    public static final RegistryObject<EntityType<FranciscoDwellerEntity>> FRANCISCO_DWELLER =
            ENTITIES.register("francisco_dweller",
                    () -> EntityType.Builder.of(FranciscoDwellerEntity::new, MobCategory.MONSTER)
                            .sized(4.0f, 5.0f)
                            .clientTrackingRange(10)
                            .build("francisco_dweller"));

    public static final RegistryObject<EntityType<KauanDwellerEntity>> KAUAN_DWELLER =
            ENTITIES.register("kauan_dweller",
                    () -> EntityType.Builder.of(KauanDwellerEntity::new, MobCategory.MONSTER)
                            .sized(0.8f, 2.5f)
                            .clientTrackingRange(10)
                            .build("kauan_dweller"));

    public static final RegistryObject<EntityType<EnzoDwellerEntity>> ENZO_DWELLER =
            ENTITIES.register("enzo_dweller",
                    () -> EntityType.Builder.of(EnzoDwellerEntity::new, MobCategory.MONSTER)
                            .sized(0.8f, 2.0f)
                            .clientTrackingRange(10)
                            .build("enzo_dweller"));

    public static void registerSpawnPlacements() {
        SpawnPlacements.register(FRANCISCO_DWELLER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                FranciscoDwellerEntity::checkFranciscSpawnRules);

        SpawnPlacements.register(KAUAN_DWELLER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                KauanDwellerEntity::checkKauanSpawnRules);

        SpawnPlacements.register(ENZO_DWELLER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                EnzoDwellerEntity::checkEnzoSpawnRules);
    }

    @SubscribeEvent
    public static void onAttributeCreate(EntityAttributeCreationEvent event) {
        event.put(FRANCISCO_DWELLER.get(), FranciscoDwellerEntity.createAttributes().build());
        event.put(KAUAN_DWELLER.get(), KauanDwellerEntity.createAttributes().build());
        event.put(ENZO_DWELLER.get(), EnzoDwellerEntity.createAttributes().build());
    }
}
