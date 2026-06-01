package com.dwellers.mod.client.model;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.entity.EnzoDwellerEntity;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class EnzoDwellerModel extends GeoModel<EnzoDwellerEntity> {
    @Override
    public ResourceLocation getModelResource(EnzoDwellerEntity object) {
        return new ResourceLocation(DwellersMod.MOD_ID, "geo/enzo_dweller.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(EnzoDwellerEntity object) {
        return new ResourceLocation(DwellersMod.MOD_ID, "textures/entity/enzo_dweller.png");
    }

    @Override
    public ResourceLocation getAnimationResource(EnzoDwellerEntity animatable) {
        return new ResourceLocation(DwellersMod.MOD_ID, "animations/enzo_dweller.animation.json");
    }
}
