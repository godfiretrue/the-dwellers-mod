package com.dwellers.mod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class TooltipItem extends Item {
    private final String descKey;
    private final String hintKey;

    public TooltipItem(Properties props, String descKey, String hintKey) {
        super(props);
        this.descKey = descKey;
        this.hintKey = hintKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(descKey).withStyle(ChatFormatting.GRAY));
        if (hintKey != null && !hintKey.isBlank()) {
            tooltip.add(Component.literal(""));
            tooltip.add(Component.translatable(hintKey).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
