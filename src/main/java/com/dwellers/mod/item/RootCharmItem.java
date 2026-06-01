package com.dwellers.mod.item;

import com.dwellers.mod.entity.FranciscoDwellerEntity;
import com.dwellers.mod.entity.HorrorDirector;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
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

public class RootCharmItem extends Item {
    public RootCharmItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        // Root charm — delays Francisco's rage transformation for 30 seconds
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.FRANCISCO_ROOT_CAGE.get(), SoundSource.PLAYERS, 0.5f, 1.0f);

        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.WARPED_SPORE,
                    player.getX(), player.getY() + 1, player.getZ(), 30, 0.5, 0.5, 0.5, 0.03);

            // Find nearby Francisco and delay rage
            var franciscoList = server.getEntitiesOfClass(FranciscoDwellerEntity.class,
                    player.getBoundingBox().inflate(48), e -> e.isAlive() && !e.isBossActive());
            for (var f : franciscoList) {
                // Charm reduces rage buildup
                f.setRaging(false);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                HorrorDirector.get(server).delayFrancisco(serverPlayer);
                MutableComponent feedback = franciscoList.isEmpty()
                        ? Component.translatable("item.the_dwellers.root_charm.use.empty")
                        : Component.translatable("item.the_dwellers.root_charm.use.success");
                player.displayClientMessage(feedback.withStyle(franciscoList.isEmpty() ? ChatFormatting.GRAY : ChatFormatting.DARK_GREEN), true);
            }
        }

        stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.root_charm.desc").withStyle(ChatFormatting.DARK_GREEN));
        tooltip.add(Component.translatable("item.the_dwellers.root_charm.hint").withStyle(ChatFormatting.GRAY));
    }
}
