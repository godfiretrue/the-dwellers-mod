package com.dwellers.mod.client.model;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.entity.KauanDwellerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class KauanDwellerModel extends GeoModel<KauanDwellerEntity> {
    @Override
    public ResourceLocation getModelResource(KauanDwellerEntity object) {
        return new ResourceLocation(DwellersMod.MOD_ID, "geo/kauan_dweller.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(KauanDwellerEntity object) {
        return new ResourceLocation(DwellersMod.MOD_ID, "textures/entity/kauan_dweller.png");
    }

    @Override
    public ResourceLocation getAnimationResource(KauanDwellerEntity animatable) {
        return new ResourceLocation(DwellersMod.MOD_ID, "animations/kauan_dweller.animation.json");
    }
}
