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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

public class VeilLanternItem extends Item {
    public VeilLanternItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        Component.translatable("item.the_dwellers.veil_lantern.cooldown").withStyle(ChatFormatting.GRAY),
                        true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.KAUAN_SEEN_FREEZE.get(), SoundSource.PLAYERS, 0.7f, 1.25f);

        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            var kauanList = server.getEntitiesOfClass(KauanDwellerEntity.class,
                    player.getBoundingBox().inflate(48), entity -> entity.isAlive());
            for (var kauan : kauanList) {
                kauan.setInvisible(false);
                kauan.addEffect(new MobEffectInstance(MobEffects.GLOWING, 300, 0, false, false));
                server.sendParticles(ParticleTypes.END_ROD,
                        kauan.getX(), kauan.getY() + 1.1, kauan.getZ(), 26, 0.5, 0.6, 0.5, 0.045);
            }

            server.sendParticles(ParticleTypes.REVERSE_PORTAL,
                    player.getX(), player.getY() + 1, player.getZ(), 28, 0.7, 0.6, 0.7, 0.025);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, false, false));

            HorrorDirector director = HorrorDirector.get(server);
            director.addFamiliarity(serverPlayer, 0.06f);
            director.recordBehavior(serverPlayer, HorrorDirector.PlayerBehavior.EYE_CONTACT_KAUAN);

            MutableComponent feedback = kauanList.isEmpty()
                    ? Component.translatable("item.the_dwellers.veil_lantern.use.empty")
                    : Component.translatable("item.the_dwellers.veil_lantern.use.success", kauanList.size());
            player.displayClientMessage(feedback.withStyle(kauanList.isEmpty() ? ChatFormatting.GRAY : ChatFormatting.AQUA), true);
        }

        player.getCooldowns().addCooldown(this, 120);
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.the_dwellers.veil_lantern.desc1").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("item.the_dwellers.veil_lantern.desc2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.the_dwellers.veil_lantern.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
