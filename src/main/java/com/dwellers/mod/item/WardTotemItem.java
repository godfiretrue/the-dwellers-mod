package com.dwellers.mod.item;

import com.dwellers.mod.config.ModConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class WardTotemItem extends Item {
    public WardTotemItem(Properties props) {
        super(props);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide) return;
        if (entity instanceof Player player && selected) {
            player.addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0, true, false));

            if (player.tickCount % 40 == 0) {
                player.getCooldowns().addCooldown(this, 5);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.ward_totem.desc1").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("item.the_dwellers.ward_totem.desc2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable("item.the_dwellers.ward_totem.hint").withStyle(ChatFormatting.DARK_GREEN));
    }
}
