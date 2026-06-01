package com.dwellers.mod.item;

import com.dwellers.mod.entity.FranciscoDwellerEntity;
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

public class RootTotemItem extends Item {
    public RootTotemItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.FRANCISCO_ROOT_CAGE.get(), SoundSource.PLAYERS, 0.7f, 0.75f);

        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            server.sendParticles(ParticleTypes.WARPED_SPORE,
                    player.getX(), player.getY() + 1, player.getZ(), 50, 0.8, 0.8, 0.8, 0.035);
            server.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                    player.getX(), player.getY() + 0.1, player.getZ(), 24, 1.6, 0.05, 1.6, 0.02);

            var franciscoList = server.getEntitiesOfClass(FranciscoDwellerEntity.class,
                    player.getBoundingBox().inflate(64), entity -> entity.isAlive() && !entity.isBossActive());
            for (var francisco : franciscoList) {
                francisco.setRaging(false);
            }

            HorrorDirector.get(server).delayFranciscoLong(serverPlayer);
        }

        stack.shrink(1);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.root_totem.desc1").withStyle(ChatFormatting.DARK_GREEN));
        tooltip.add(Component.translatable("item.the_dwellers.root_totem.desc2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal(""));
        tooltip.add(Component.translatable("item.the_dwellers.root_totem.hint").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.the_dwellers.dweller_diary.entry.1.3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
