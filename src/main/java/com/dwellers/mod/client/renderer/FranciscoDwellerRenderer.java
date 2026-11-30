package com.dwellers.mod.client.renderer;

import com.dwellers.mod.client.model.FranciscoDwellerModel;
import com.dwellers.mod.entity.FranciscoDwellerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public class FranciscoDwellerRenderer extends GeoEntityRenderer<FranciscoDwellerEntity> {
    public FranciscoDwellerRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new FranciscoDwellerModel());
        this.shadowRadius = 3.0f;
    }

    @Override
    public void render(FranciscoDwellerEntity entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float scale = entity.isBossForm() ? 2.0f : 1.5f;
        // GeckoLib pushes/pops its own matrix inside super.render(), so our
        // scaling must be inside a matching pair or it leaks to every entity
        // rendered after this one.
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }
}
