package com.dwellers.mod.entity.ai;

import com.dwellers.mod.entity.EnzoDwellerEntity;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

public class AmbushGoal extends Goal {
    private final EnzoDwellerEntity entity;
    private EnzoDwellerEntity.AmbushPhase phase = EnzoDwellerEntity.AmbushPhase.STALKING;
    private int stateTimer = 0;
    // Absolute tick at which another ambush may start. Using a timestamp keeps
    // canUse() side-effect free and lets the cooldown elapse while this goal
    // is not running.
    private int ambushReadyTick = 0;
    private int feintCount = 0;
    private int playerStillTimer = 0;

    private static final double STALK_RADIUS = 24.0;
    private static final double AMBUSH_RANGE = 5.0;

    public AmbushGoal(EnzoDwellerEntity entity) {
        this.entity = entity;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = entity.getTarget();
        if (target == null || !target.isAlive()) return false;
        if (!entity.canAttack()) return false;

        double dist = entity.distanceTo(target);
        if (dist > STALK_RADIUS + 5) return false;

        if (entity.tickCount < ambushReadyTick) return false;
        return dist <= STALK_RADIUS + 5;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity target = entity.getTarget();
        return target != null && target.isAlive() && entity.canAttack()
                && entity.distanceTo(target) <= STALK_RADIUS + 8;
    }

    @Override
    public void start() {
        phase = EnzoDwellerEntity.AmbushPhase.STALKING;
        stateTimer = 0;
        feintCount = 0;
        playerStillTimer = 0;
        entity.setAmbushPhase(phase);
    }

    @Override
    public void tick() {
        if (entity.getTarget() == null) return;
        if (!entity.canAttack()) return;

        LivingEntity target = entity.getTarget();
        double dist = entity.distanceTo(target);
        stateTimer++;
        entity.setAmbushPhase(phase);

        if (target instanceof Player player) {
            boolean looking = entity.isPlayerLookingAtMe(player);
            boolean los = entity.hasLineOfSight(player);
            boolean bright = entity.level().getBrightness(LightLayer.BLOCK, entity.blockPosition()) > 7;

            if (bright) {
                seekDarkness(target, dist);
                return;
            }

            if (los && dist < 5 && looking) {
                entity.getNavigation().stop();
                entity.lookAt(target, 360, 360);
                return;
            }

            if (entity.getDeltaMovement().horizontalDistanceSqr() < 0.01) {
                playerStillTimer++;
            } else {
                playerStillTimer = Math.max(0, playerStillTimer - 1);
            }
        }

        switch (phase) {
            case STALKING -> handleStalking(target, dist);
            case CIRCLING -> handleCircling(target, dist);
            case HIDING -> handleHiding(target, dist);
            case SETUP -> handleSetup(target, dist);
            case READY -> handleReady(target, dist);
            case ATTACKING -> handleAttacking(target, dist);
            case FLEEING -> handleFleeing(target, dist);
            case RETREAT -> {} // handled by entity
        }
    }

    private void seekDarkness(LivingEntity target, double dist) {
        BlockPos entityPos = entity.blockPosition();
        BlockPos dark = null;
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++) {
                BlockPos check = entityPos.offset(x, 0, z);
                if (entity.level().getBrightness(LightLayer.BLOCK, check) < 4) {
                    if (dark == null || entity.distanceToSqr(check.getX(), check.getY(), check.getZ()) <
                            entity.distanceToSqr(dark.getX(), dark.getY(), dark.getZ())) {
                        dark = check;
                    }
                }
            }
        if (dark != null) {
            entity.getNavigation().moveTo(dark.getX(), dark.getY(), dark.getZ(), 0.8);
        } else {
            entity.getNavigation().moveTo(target, 0.6);
        }
    }

    private void handleStalking(LivingEntity target, double dist) {
        Vec3 cover = entity.findCoverSpot(target);
        if (cover != null && dist > 6) {
            entity.getNavigation().moveTo(cover.x, cover.y, cover.z, 0.8);
        } else {
            entity.getNavigation().moveTo(target, 0.7);
        }

        if (dist < 15 && entity.getRandom().nextInt(40) == 0) {
            phase = EnzoDwellerEntity.AmbushPhase.CIRCLING;
            stateTimer = 0;
        }

        if (stateTimer > 100) {
            phase = EnzoDwellerEntity.AmbushPhase.CIRCLING;
            stateTimer = 0;
        }
    }

    private void handleCircling(LivingEntity target, double dist) {
        double angle = entity.getRandom().nextDouble() * Math.PI * 2;
        Vec3 circlePos = target.position().add(
                Math.cos(angle) * 6,
                0,
                Math.sin(angle) * 6
        );

        entity.getNavigation().moveTo(circlePos.x, circlePos.y, circlePos.z, 0.9);

        if (stateTimer > 50) {
            phase = EnzoDwellerEntity.AmbushPhase.HIDING;
            stateTimer = 0;
        }

        if (entity.getRandom().nextInt(70) == 0 && feintCount < 2) {
            feintCount++;
            entity.getNavigation().moveTo(target, 1.3);
            entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    ModSounds.ENZO_BREATHE.get(), SoundSource.HOSTILE, 0.3f, 1.5f);
            if (entity.level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.SMOKE,
                        entity.getX(), entity.getY() + 0.5, entity.getZ(),
                        3, 0.2, 0.2, 0.2, 0);
            }
        }
    }

    private void handleHiding(LivingEntity target, double dist) {
        phase = EnzoDwellerEntity.AmbushPhase.SETUP;
        stateTimer = 0;
    }

    private void handleSetup(LivingEntity target, double dist) {
        Vec3 predicted = target.position().add(target.getDeltaMovement().scale(12));
        Vec3 ambushPos = predicted.add(
                (entity.getRandom().nextDouble() - 0.5) * 5,
                0,
                (entity.getRandom().nextDouble() - 0.5) * 5
        );

        entity.getNavigation().moveTo(ambushPos.x, ambushPos.y, ambushPos.z, 0.7);

        if (entity.distanceToSqr(ambushPos) < 9 || stateTimer > 80) {
            phase = EnzoDwellerEntity.AmbushPhase.READY;
            stateTimer = 0;
            entity.setSilent(true);
        }
    }

    private void handleReady(LivingEntity target, double dist) {
        entity.getNavigation().stop();
        entity.lookAt(target, 360, 360);

        if (target instanceof Player player) {
            boolean distracted = entity.isPlayerDistracted(player);
            boolean vulnerable = player.getHealth() < player.getMaxHealth() * 0.5f;
            boolean still = playerStillTimer > 10;
            boolean facingAway = !entity.isPlayerLookingAtMe(player);

            boolean shouldAmbush = (distracted || vulnerable || still || dist < AMBUSH_RANGE);

            if (shouldAmbush && dist <= AMBUSH_RANGE + 2) {
                entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                        ModSounds.ENZO_LAUGH.get(), SoundSource.HOSTILE, 0.4f, 1.4f);
                phase = EnzoDwellerEntity.AmbushPhase.ATTACKING;
                stateTimer = 0;
                entity.setSilent(false);
            } else if (distracted || facingAway) {
                entity.getNavigation().moveTo(target, 1.3);
            }
        }

        if (stateTimer > 120) {
            phase = EnzoDwellerEntity.AmbushPhase.CIRCLING;
            stateTimer = 0;
            entity.setSilent(false);
        }
    }

    private void handleAttacking(LivingEntity target, double dist) {
        boolean hurt = entity.doHurtTarget(target);

        if (entity.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.POOF,
                    target.getX(), target.getY() + 0.5, target.getZ(),
                    12, 0.5, 0.5, 0.5, 0.1);
        }

        if (!hurt) {
            entity.getNavigation().moveTo(
                    entity.getX() + (entity.getX() - target.getX()) * 5,
                    entity.getY(),
                    entity.getZ() + (entity.getZ() - target.getZ()) * 5,
                    2.0
            );
        }

        phase = EnzoDwellerEntity.AmbushPhase.FLEEING;
        stateTimer = 0;
    }

    private void handleFleeing(LivingEntity target, double dist) {
        if (stateTimer > 20 || dist > STALK_RADIUS) {
            phase = EnzoDwellerEntity.AmbushPhase.RETREAT;
            stateTimer = 0;
            ambushReadyTick = entity.tickCount + 100 + entity.getRandom().nextInt(80);
            return;
        }

        entity.getNavigation().moveTo(
                entity.getX() + (entity.getX() - target.getX()) * 3,
                entity.getY(),
                entity.getZ() + (entity.getZ() - target.getZ()) * 3,
                1.5
        );

        if (entity.level() instanceof ServerLevel server && entity.getRandom().nextInt(8) == 0) {
            server.sendParticles(ParticleTypes.SMOKE,
                    entity.getX(), entity.getY() + 0.5, entity.getZ(),
                    2, 0.3, 0.3, 0.3, 0.05);
        }
    }

    @Override
    public void stop() {
        entity.setSilent(false);
    }
}
