package com.dwellers.mod.item;

import com.dwellers.mod.entity.EnzoDwellerEntity;
import com.dwellers.mod.entity.HorrorDirector;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class CaveFlareItem extends Item {
    public CaveFlareItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        // Cave flare — forces Enzo to retreat but attracts future attention
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0f, 1.0f);

        if (level instanceof ServerLevel server) {
            // Bright light particles
            server.sendParticles(ParticleTypes.FLAME,
                    player.getX(), player.getY() + 1, player.getZ(), 50, 1, 1, 1, 0.05);
            server.sendParticles(ParticleTypes.LAVA,
                    player.getX(), player.getY() + 1, player.getZ(), 30, 0.5, 0.5, 0.5, 0.03);

            // Force nearby Enzo to retreat
            var enzoList = server.getEntitiesOfClass(EnzoDwellerEntity.class,
                    player.getBoundingBox().inflate(32), e -> e.isAlive());
            for (var enzo : enzoList) {
                enzo.setTarget(null);
                enzo.setDeltaMovement(
                        enzo.getDeltaMovement().add(
                                (enzo.getX() - player.getX()) * 0.5,
                                0.5,
                                (enzo.getZ() - player.getZ()) * 0.5));
            }
            if (player instanceof ServerPlayer serverPlayer) {
                HorrorDirector director = HorrorDirector.get(server);
                director.addFlareAttention(serverPlayer);
                director.recordBehavior(serverPlayer, HorrorDirector.PlayerBehavior.USE_TORCH);
                MutableComponent feedback = enzoList.isEmpty()
                        ? Component.translatable("item.the_dwellers.cave_flare.use.empty")
                        : Component.translatable("item.the_dwellers.cave_flare.use.success");
                player.displayClientMessage(feedback.withStyle(enzoList.isEmpty() ? ChatFormatting.GRAY : ChatFormatting.GOLD), true);
            }
        }

        stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.cave_flare.desc").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("item.the_dwellers.cave_flare.hint").withStyle(ChatFormatting.GRAY));
    }
}
