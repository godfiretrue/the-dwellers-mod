package com.dwellers.mod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class AncientPageItem extends Item {
    private final int pageIndex;
    private static final int ENTRY_COUNT = 6;
    private static final int ENTRY_LINES = 3;

    public AncientPageItem(Properties props, int pageIndex) {
        super(props);
        this.pageIndex = pageIndex;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        int idx = pageIndex % ENTRY_COUNT;

        tooltip.add(Component.translatable("item.the_dwellers.ancient_page.entry_header", idx + 1, ENTRY_COUNT)
                .withStyle(ChatFormatting.DARK_GRAY));
        for (int line = 1; line <= ENTRY_LINES; line++) {
            tooltip.add(Component.literal("\"")
                    .append(Component.translatable("item.the_dwellers.ancient_page.entry." + idx + "." + line)
                            .withStyle(ChatFormatting.DARK_GRAY))
                    .append(Component.literal("\"")));
        }

        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable("item.the_dwellers.ancient_page.hint").withStyle(ChatFormatting.GRAY));
    }
}
