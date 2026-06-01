package com.dwellers.mod.client.renderer;

import com.dwellers.mod.client.model.KauanDwellerModel;
import com.dwellers.mod.entity.KauanDwellerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class KauanDwellerRenderer extends GeoEntityRenderer<KauanDwellerEntity> {
    public KauanDwellerRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new KauanDwellerModel());
        this.shadowRadius = 0.5f;
    }
}
