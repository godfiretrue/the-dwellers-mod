package com.dwellers.mod.entity.ai;

import com.dwellers.mod.entity.KauanDwellerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class StalkerGoal extends Goal {
    private final KauanDwellerEntity entity;
    private KauanDwellerEntity.StalkPhase phase = KauanDwellerEntity.StalkPhase.HIDDEN;
    private int stateTimer = 0;
    private int effectCooldown = 0;
    private int disappearCooldown = 0;
    private int reappearCooldown = 0;

    private static final double STALK_RADIUS = 20.0;
    private static final double CLOSE_RADIUS = 7.0;

    public StalkerGoal(KauanDwellerEntity entity) {
        this.entity = entity;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = entity.getTarget();
        return target != null && target.isAlive() && entity.distanceTo(target) <= 48.0
                && !entity.isInvisible();
    }

    @Override
    public boolean canContinueToUse() {
        // canUse() rejects invisible entities, but the DISAPPEARED phase must
        // keep ticking while the stalker is invisible so it can reappear.
        if (phase == KauanDwellerEntity.StalkPhase.DISAPPEARED) {
            LivingEntity target = entity.getTarget();
            return target != null && target.isAlive();
        }
        return canUse();
    }

    @Override
    public void start() {
        phase = KauanDwellerEntity.StalkPhase.STALKING;
        stateTimer = 0;
        entity.setStalkPhase(phase);
        entity.setInvisible(false);
    }

    @Override
    public void tick() {
        if (entity.getTarget() == null) return;
        LivingEntity target = entity.getTarget();
        double dist = entity.distanceTo(target);
        stateTimer++;
        entity.setStalkMeter(entity.getStalkMeter());

        if (reappearCooldown > 0) reappearCooldown--;

        boolean playerLooking = target instanceof Player player && entity.isLookingAtMe(player);

        if (playerLooking && phase != KauanDwellerEntity.StalkPhase.FLEEING
                && phase != KauanDwellerEntity.StalkPhase.DISAPPEARED) {
            phase = KauanDwellerEntity.StalkPhase.FROZEN;
            entity.setStalkPhase(phase);
            entity.getNavigation().stop();
            entity.lookAt(target, 360, 360);
            return;
        }

        switch (phase) {
            case FROZEN:
                if (!playerLooking) {
                    phase = KauanDwellerEntity.StalkPhase.STALKING;
                    stateTimer = 0;
                }
                break;

            case STALKING:
                handleStalking(target, dist);
                break;

            case CLOSE:
                handleClose(target, dist);
                break;

            case TORMENT:
                handleTorment(target, dist);
                break;

            case FLEEING:
                handleFleeing(target, dist);
                break;

            case DISAPPEARED:
                handleDisappeared(target);
                break;

            default:
                phase = KauanDwellerEntity.StalkPhase.STALKING;
        }

        entity.setStalkPhase(phase);

        if (effectCooldown > 0) effectCooldown--;
        if (disappearCooldown > 0) disappearCooldown--;
    }

    private void handleStalking(LivingEntity target, double dist) {
        entity.getNavigation().stop();

        double orbitAngle = stateTimer * 0.06;
        Vec3 orbitPos = target.position().add(
                Math.cos(orbitAngle) * STALK_RADIUS,
                0,
                Math.sin(orbitAngle) * STALK_RADIUS
        );

        if (entity.distanceToSqr(orbitPos) > 4) {
            entity.getNavigation().moveTo(orbitPos.x, orbitPos.y, orbitPos.z, 0.8);
        }

        entity.lookAt(target, 360, 360);

        if (entity.getRandom().nextInt(40) == 0) {
            entity.playStalkSound();
        }

        if (dist < STALK_RADIUS + 2 && entity.getRandom().nextInt(60) == 0) {
            if (disappearCooldown <= 0 && entity.getRandom().nextBoolean()) {
                phase = KauanDwellerEntity.StalkPhase.DISAPPEARED;
                stateTimer = 0;
                doDisappear();
                return;
            }
            phase = KauanDwellerEntity.StalkPhase.CLOSE;
            stateTimer = 0;
        }
    }

    private void handleClose(LivingEntity target, double dist) {
        if (dist < CLOSE_RADIUS) {
            phase = KauanDwellerEntity.StalkPhase.TORMENT;
            stateTimer = 0;
            return;
        }

        Vec3 behind = target.position().subtract(target.getLookAngle().normalize().scale(3));
        entity.getNavigation().moveTo(behind.x, behind.y, behind.z, 0.6);
        entity.lookAt(target, 360, 360);

        if (stateTimer > 120) {
            phase = KauanDwellerEntity.StalkPhase.STALKING;
            stateTimer = 0;
        }
    }

    private void handleTorment(LivingEntity target, double dist) {
        if (stateTimer > 100) {
            phase = entity.getRandom().nextBoolean()
                    ? KauanDwellerEntity.StalkPhase.FLEEING
                    : KauanDwellerEntity.StalkPhase.STALKING;
            stateTimer = 0;
            return;
        }

        if (effectCooldown <= 0 && target instanceof Player player) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
            effectCooldown = 50;

            if (player.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.SCULK_SOUL,
                        player.getX(), player.getY() + 1, player.getZ(),
                        8, 1, 1, 1, 0.05);
            }
        }

        entity.getNavigation().moveTo(target, 0.8);
        entity.lookAt(target, 360, 360);
    }

    private void handleFleeing(LivingEntity target, double dist) {
        if (stateTimer > 40) {
            if (disappearCooldown <= 0) {
                doDisappear();
                phase = KauanDwellerEntity.StalkPhase.DISAPPEARED;
                stateTimer = 0;
                return;
            }
            phase = KauanDwellerEntity.StalkPhase.STALKING;
            stateTimer = 0;
            reappearCooldown = 60;
            return;
        }

        Vec3 fleeDir = entity.position().subtract(target.position()).normalize();
        entity.getNavigation().moveTo(
                entity.getX() + fleeDir.x * 20,
                entity.getY(),
                entity.getZ() + fleeDir.z * 20,
                1.5
        );

        if (entity.level() instanceof ServerLevel server && entity.getRandom().nextInt(5) == 0) {
            server.sendParticles(ParticleTypes.SMOKE,
                    entity.getX(), entity.getY() + 1, entity.getZ(),
                    3, 0.3, 0.3, 0.3, 0.05);
        }
    }

    private void handleDisappeared(LivingEntity target) {
        if (stateTimer > 80) {
            Vec3 reappear = findReappear(target);
            if (reappear != null) {
                entity.teleportTo(reappear.x, reappear.y, reappear.z);
                if (entity.level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.SCULK_SOUL,
                            reappear.x, reappear.y, reappear.z,
                            12, 0.8, 0.5, 0.8, 0.05);
                }
            }
            // Always restore visibility, even when no valid reappear spot was
            // found, otherwise the entity stays permanently invisible.
            entity.setInvisible(false);
            phase = KauanDwellerEntity.StalkPhase.STALKING;
            entity.setStalkPhase(phase);
            stateTimer = 0;
            disappearCooldown = 120;
        }
    }

    private void doDisappear() {
        if (entity.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SMOKE,
                    entity.getX(), entity.getY() + 1, entity.getZ(),
                    20, 0.5, 0.5, 0.5, 0.1);
            server.sendParticles(ParticleTypes.SCULK_SOUL,
                    entity.getX(), entity.getY() + 1, entity.getZ(),
                    10, 0.5, 0.5, 0.5, 0.1);
        }
        // Vanish in place; handleDisappeared() teleports the entity back to a
        // valid spot behind the target after the timer elapses. Discarding here
        // would make the whole DISAPPEARED phase unreachable.
        entity.setInvisible(true);
        entity.getNavigation().stop();
    }

    private Vec3 findReappear(LivingEntity target) {
        Vec3 behind = target.position().subtract(
                target.getLookAngle().normalize().scale(6 + entity.getRandom().nextInt(8))
        );
        behind = behind.add(
                (entity.getRandom().nextDouble() - 0.5) * 8,
                0,
                (entity.getRandom().nextDouble() - 0.5) * 8
        );
        BlockPos pos = BlockPos.containing(behind);
        Level level = entity.level();

        for (int y = 0; y > -6; y--) {
            BlockPos check = pos.offset(0, y, 0);
            BlockState below = level.getBlockState(check.below());
            BlockState at = level.getBlockState(check);
            if (!below.isAir() && at.isAir() && level.getBlockState(check.above()).isAir()) {
                return new Vec3(check.getX() + 0.5, check.getY(), check.getZ() + 0.5);
            }
        }
        return null;
    }

    @Override
    public void stop() {
        entity.setInvisible(false);
    }
}
