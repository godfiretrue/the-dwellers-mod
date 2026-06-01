package com.dwellers.mod.client.model;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.entity.FranciscoDwellerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class FranciscoDwellerModel extends GeoModel<FranciscoDwellerEntity> {
    private static final ResourceLocation NORMAL_MODEL =
            new ResourceLocation(DwellersMod.MOD_ID, "geo/francisco_dweller.geo.json");
    private static final ResourceLocation NORMAL_TEXTURE =
            new ResourceLocation(DwellersMod.MOD_ID, "textures/entity/francisco_dweller.png");
    private static final ResourceLocation NORMAL_ANIMATIONS =
            new ResourceLocation(DwellersMod.MOD_ID, "animations/francisco_dweller.animation.json");

    private static final ResourceLocation BOSS_MODEL =
            new ResourceLocation(DwellersMod.MOD_ID, "geo/francisco_dweller_boss.geo.json");
    private static final ResourceLocation BOSS_TEXTURE =
            new ResourceLocation(DwellersMod.MOD_ID, "textures/entity/francisco_dweller_boss.png");
    private static final ResourceLocation BOSS_ANIMATIONS =
            new ResourceLocation(DwellersMod.MOD_ID, "animations/francisco_dweller_boss.animation.json");

    @Override
    public ResourceLocation getModelResource(FranciscoDwellerEntity entity) {
        return entity.isBossActive() ? BOSS_MODEL : NORMAL_MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FranciscoDwellerEntity entity) {
        return entity.isBossActive() ? BOSS_TEXTURE : NORMAL_TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FranciscoDwellerEntity entity) {
        return entity.isBossActive() ? BOSS_ANIMATIONS : NORMAL_ANIMATIONS;
    }
}
