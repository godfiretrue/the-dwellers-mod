package com.dwellers.mod.client.renderer;

import com.dwellers.mod.client.model.EnzoDwellerModel;
import com.dwellers.mod.entity.EnzoDwellerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class EnzoDwellerRenderer extends GeoEntityRenderer<EnzoDwellerEntity> {
    public EnzoDwellerRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new EnzoDwellerModel());
        this.shadowRadius = 0.6f;
    }
}
