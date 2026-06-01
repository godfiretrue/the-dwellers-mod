package com.dwellers.mod.client;

import com.dwellers.mod.DwellersMod;
import com.dwellers.mod.client.renderer.EnzoDwellerRenderer;
import com.dwellers.mod.client.renderer.FranciscoDwellerRenderer;
import com.dwellers.mod.client.renderer.KauanDwellerRenderer;
import com.dwellers.mod.registration.ModEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.EntityRenderersEvent;

@Mod.EventBusSubscriber(modid = DwellersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FRANCISCO_DWELLER.get(), FranciscoDwellerRenderer::new);
        event.registerEntityRenderer(ModEntities.KAUAN_DWELLER.get(), KauanDwellerRenderer::new);
        event.registerEntityRenderer(ModEntities.ENZO_DWELLER.get(), EnzoDwellerRenderer::new);
    }
}
