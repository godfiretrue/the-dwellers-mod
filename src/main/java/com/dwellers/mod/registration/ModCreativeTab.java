package com.dwellers.mod.registration;

import com.dwellers.mod.DwellersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = DwellersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModCreativeTab {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DwellersMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> THE_DWELLERS_TAB = TABS.register("the_dwellers",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModItems.WARD_TOTEM.get()))
                    .title(Component.translatable("itemGroup.the_dwellers"))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.ANCIENT_PAGE_1.get());
                        output.accept(ModItems.ANCIENT_PAGE_2.get());
                        output.accept(ModItems.ANCIENT_PAGE_3.get());
                        output.accept(ModItems.ANCIENT_PAGE_4.get());
                        output.accept(ModItems.ANCIENT_PAGE_5.get());
                        output.accept(ModItems.ANCIENT_PAGE_6.get());
                        output.accept(ModItems.DWELLER_DIARY.get());
                        output.accept(ModItems.WARD_TOTEM.get());
                        output.accept(ModItems.SALT_WARD.get());
                        output.accept(ModItems.ECHO_BELL.get());
                        output.accept(ModItems.ROOT_CHARM.get());
                        output.accept(ModItems.CAVE_FLARE.get());
                        output.accept(ModItems.ROOT_TOTEM.get());
                        output.accept(ModItems.VEIL_LANTERN.get());
                        output.accept(ModItems.CLAW_TALISMAN.get());
                        output.accept(ModItems.FRANCISCO_ROOT_HEART.get());
                        output.accept(ModItems.KAUAN_VEIL_FRAGMENT.get());
                        output.accept(ModItems.ENZO_CLAW_SHARD.get());
                        output.accept(ModItems.FRANCISCO_SPAWN_EGG.get());
                        output.accept(ModItems.KAUAN_SPAWN_EGG.get());
                        output.accept(ModItems.ENZO_SPAWN_EGG.get());
                    })
                    .build());

    public static void register(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
