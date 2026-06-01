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

public class ClawTalismanItem extends Item {
    public ClawTalismanItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ENZO_WARNING_CLICK.get(), SoundSource.PLAYERS, 0.6f, 0.6f);

        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            server.sendParticles(ParticleTypes.SCULK_SOUL,
                    player.getX(), player.getY() + 0.8, player.getZ(), 36, 0.8, 0.35, 0.8, 0.02);
            HorrorDirector.get(server).primeEnzoAmbushWard(serverPlayer);
        }

        stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.claw_talisman.desc1").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("item.the_dwellers.claw_talisman.desc2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable("item.the_dwellers.claw_talisman.hint").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.the_dwellers.dweller_diary.entry.4.2").withStyle(ChatFormatting.DARK_GRAY));
    }
}
