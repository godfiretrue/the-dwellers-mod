package com.dwellers.mod.item;

import com.dwellers.mod.entity.HorrorDirector;
import com.dwellers.mod.entity.KauanDwellerEntity;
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

public class EchoBellItem extends Item {
    public EchoBellItem(Properties props) { super(props); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        // Ring bell — reveals any nearby Kauan
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.KAUAN_WHISPER.get(), SoundSource.PLAYERS, 1.0f, 1.5f);

        if (level instanceof ServerLevel server) {
            // Reveal Kauan within 40 blocks
            var kauanList = server.getEntitiesOfClass(KauanDwellerEntity.class,
                    player.getBoundingBox().inflate(40), e -> e.isAlive());
            for (var kauan : kauanList) {
                kauan.setInvisible(false);
                kauan.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.GLOWING, 200, 0, false, false));
                server.sendParticles(ParticleTypes.END_ROD,
                        kauan.getX(), kauan.getY() + 1, kauan.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
            }
            if (player instanceof ServerPlayer serverPlayer) {
                HorrorDirector director = HorrorDirector.get(server);
                director.addFamiliarity(serverPlayer, 0.03f);
                director.recordBehavior(serverPlayer, HorrorDirector.PlayerBehavior.EYE_CONTACT_KAUAN);
                MutableComponent feedback = kauanList.isEmpty()
                        ? Component.translatable("item.the_dwellers.echo_bell.use.empty")
                        : Component.translatable("item.the_dwellers.echo_bell.use.success", kauanList.size());
                player.displayClientMessage(feedback.withStyle(kauanList.isEmpty() ? ChatFormatting.GRAY : ChatFormatting.AQUA), true);
            }
        }

        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.echo_bell.desc").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item.the_dwellers.echo_bell.hint").withStyle(ChatFormatting.GRAY));
    }
}
