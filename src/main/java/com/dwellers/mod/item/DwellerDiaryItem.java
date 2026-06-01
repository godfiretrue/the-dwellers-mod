package com.dwellers.mod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class DwellerDiaryItem extends Item {
    private static final String PAGE_TAG = "DiaryPage";
    private static final int ENTRY_COUNT = 6;

    public DwellerDiaryItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            CompoundTag tag = stack.getOrCreateTag();
            int page = Math.floorMod(tag.getInt(PAGE_TAG), ENTRY_COUNT);

            Component message = Component.translatable("item.the_dwellers.dweller_diary.entry_header", page + 1, ENTRY_COUNT)
                    .withStyle(ChatFormatting.DARK_RED)
                    .append("\n")
                    .append(Component.translatable("item.the_dwellers.dweller_diary.entry." + page + ".1").withStyle(ChatFormatting.GRAY))
                    .append("\n")
                    .append(Component.translatable("item.the_dwellers.dweller_diary.entry." + page + ".2").withStyle(ChatFormatting.GRAY))
                    .append("\n")
                    .append(Component.translatable("item.the_dwellers.dweller_diary.entry." + page + ".3").withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(message);
            tag.putInt(PAGE_TAG, (page + 1) % ENTRY_COUNT);
        }
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.dweller_diary.desc1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.the_dwellers.dweller_diary.desc2").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable("item.the_dwellers.dweller_diary.hint").withStyle(ChatFormatting.DARK_RED));
    }
}
