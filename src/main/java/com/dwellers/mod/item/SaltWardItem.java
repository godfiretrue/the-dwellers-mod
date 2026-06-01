package com.dwellers.mod.item;

import com.dwellers.mod.entity.HorrorDirector;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class SaltWardItem extends Item {
    public SaltWardItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        // Create salt ward circle — temporary safe zone for 60 seconds
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DWELLER_PRESENCE_LOW.get(), SoundSource.PLAYERS, 0.5f, 1.2f);

        if (level instanceof ServerLevel server) {
            // Ward circle particles
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI / 16;
                double px = player.getX() + Math.cos(angle) * 3;
                double pz = player.getZ() + Math.sin(angle) * 3;
                server.sendParticles(ParticleTypes.ITEM_SNOWBALL, px, player.getY() + 0.1, pz,
                        2, 0.1, 0, 0.1, 0.01);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                HorrorDirector.get(server).activateSaltWard(serverPlayer);
                player.displayClientMessage(Component.translatable("item.the_dwellers.salt_ward.use").withStyle(ChatFormatting.DARK_GREEN), true);
            }
        }

        // Apply ward effect: reduces dweller spawn chance for this player
        stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.salt_ward.desc").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable("item.the_dwellers.salt_ward.hint").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.the_dwellers.ancient_page.entry.0.2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
