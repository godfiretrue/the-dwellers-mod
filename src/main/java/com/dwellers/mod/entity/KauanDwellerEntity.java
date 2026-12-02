package com.dwellers.mod.entity;

import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.entity.ai.StalkerGoal;
import com.dwellers.mod.registration.ModItems;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.UUID;

public class KauanDwellerEntity extends Monster implements GeoAnimatable {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public enum StalkPhase { HIDDEN, STALKING, CLOSE, TORMENT, FROZEN, RAGE, FLEEING, DISAPPEARED }
    private StalkPhase stalkPhase = StalkPhase.HIDDEN;
    private float stalkMeter = 0f;
    private int lookTimer = 0;
    private int lookCooldown = 0;
    private int soundCooldown = 0;
    private int doorCooldown = 0;
    private int torchCooldown = 0;
    private int wallMarkCooldown = 0;
    private UUID primaryTargetId = null;
    private boolean hasSleptNearby = false;
    private float yBodyRotO = 0;

    public KauanDwellerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        // Config is loaded after the shared AttributeSupplier is built, so the
        // multipliers have to be applied to the individual entity here.
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                25.0 * ModConfig.KAUAN.healthMultiplier.get());
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                0.42 * ModConfig.KAUAN.speedMultiplier.get());
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(
                3.0 * ModConfig.KAUAN.damageMultiplier.get());
        this.setHealth(this.getMaxHealth());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 25.0)
                .add(Attributes.MOVEMENT_SPEED, 0.42)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new StalkerGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.6));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true, false));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true,
                e -> !(e instanceof FranciscoDwellerEntity || e instanceof KauanDwellerEntity || e instanceof EnzoDwellerEntity)));
    }

    public StalkPhase getStalkPhase() { return stalkPhase; }
    public void setStalkPhase(StalkPhase phase) { this.stalkPhase = phase; }
    public float getStalkMeter() { return stalkMeter; }
    public void setStalkMeter(float v) { stalkMeter = Mth.clamp(v, 0, 1); }

    public boolean hasLineOfSight(Player player) {
        Vec3 from = player.getEyePosition();
        Vec3 to = position().add(0, getEyeHeight(), 0);
        ClipContext ctx = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null);
        BlockHitResult result = level().clip(ctx);
        return result.getType() == BlockHitResult.Type.MISS;
    }

    public boolean isLookingAtMe(Player player) {
        if (!hasLineOfSight(player)) return false;
        Vec3 lookVec = player.getLookAngle().normalize();
        Vec3 toEntity = position().subtract(player.position()).normalize();
        return lookVec.dot(toEntity) > 0.35;
    }

    @Override
    public void tick() {
        super.tick();

        if (soundCooldown > 0) soundCooldown--;
        if (doorCooldown > 0) doorCooldown--;
        if (torchCooldown > 0) torchCooldown--;
        if (wallMarkCooldown > 0) wallMarkCooldown--;

        if (level().isClientSide) return;

        Player target = findStalkTarget();
        if (target == null) return;

        float lightAtEntity = level().getBrightness(LightLayer.BLOCK, blockPosition());
        boolean inBrightLight = lightAtEntity > 7 || level().canSeeSky(blockPosition());

        if (inBrightLight && stalkPhase != StalkPhase.FLEEING && stalkPhase != StalkPhase.DISAPPEARED) {
            doLightRetreat(target);
            return;
        }

        boolean looking = isLookingAtMe(target);

        if (looking) {
            lookTimer++;
            setDeltaMovement(getDeltaMovement().scale(0.05));
            getNavigation().stop();
            stalkMeter = Math.max(0f, stalkMeter - ModConfig.STALKING.meterLossOnLookPerTick.get().floatValue());

            if (lookTimer > 50 && stalkPhase == StalkPhase.CLOSE) {
                doTorchExtinguish(target);
                return;
            }

            if (lookTimer > 25) {
                doMicroTeleportBehind(target);
                lookTimer = 0;
                stalkPhase = StalkPhase.FLEEING;
                return;
            }

            stalkPhase = StalkPhase.FROZEN;

        } else {
            lookTimer = 0;

            if (stalkPhase == StalkPhase.FROZEN) {
                stalkPhase = StalkPhase.STALKING;
            }

            stalkMeter = Math.min(1f, stalkMeter + ModConfig.STALKING.meterGainPerTick.get().floatValue());

            // A badly wounded stalker stops playing cat-and-mouse and turns aggressive.
            // Do not clobber a flee or vanish telegraph owned by StalkerGoal: it keeps
            // its own phase and writes it at the end of super.tick(), so our value wins.
            if (stalkPhase != StalkPhase.FLEEING && stalkPhase != StalkPhase.DISAPPEARED) {
                if (getHealth() < getMaxHealth() * 0.3f) {
                    stalkPhase = StalkPhase.RAGE;
                } else if (stalkPhase == StalkPhase.RAGE) {
                    stalkPhase = StalkPhase.STALKING;
                }
            }
        }

        updateHeadTracking(target, looking);

        if (soundCooldown <= 0 && !looking && random.nextInt(30) == 0) {
            playFakeWhisper(target);
            soundCooldown = 60;
        }

        if (!looking && random.nextInt(60) == 0) {
            doWallMarks(target);
        }

        if (!looking && doorCooldown <= 0 && random.nextInt(50) == 0) {
            tryOpenDoor(target);
            doorCooldown = 30;
        }

        if (!looking && random.nextInt(100) == 0 && distanceTo(target) < 15) {
            doMicroTeleportBehind(target);
            stalkPhase = StalkPhase.STALKING;
        }

        if (!level().isClientSide && isInInteractableBed(target)) {
            cancelSleep(target);
        }
    }

    private Player findStalkTarget() {
        if (!ModConfig.KAUAN.enabled.get()) return null;

        List<? extends Player> players = level().players();
        if (players.isEmpty()) return null;

        if (primaryTargetId != null) {
            Player p = level().getPlayerByUUID(primaryTargetId);
            if (p != null && p.isAlive() && distanceTo(p) < 64) return p;
        }

        Player closest = null;
        double closestDist = Double.MAX_VALUE;
        for (Player p : players) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) continue;
            double d = distanceTo(p);
            if (d < closestDist) {
                closestDist = d;
                closest = p;
            }
        }

        if (closest != null) {
            primaryTargetId = closest.getUUID();
        }
        return closest;
    }

    private void updateHeadTracking(Player target, boolean looking) {
        if (looking) {
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            float targetYaw = (float) (Mth.atan2(dz, dx) * 180 / Math.PI) - 90;
            yBodyRot = targetYaw;
            yHeadRot = targetYaw;
        } else {
            yBodyRotO = yBodyRot;
        }
    }

    private ServerLevel server() { return (ServerLevel) level(); }

    public boolean isFrozen() { return stalkPhase == StalkPhase.FROZEN; }
    public boolean isRaging() { return stalkPhase == StalkPhase.RAGE; }

    private void playFakeWhisper(Player player) {
        int sides = random.nextInt(4);
        double angle = sides * Math.PI / 2 + random.nextDouble() * 0.5;
        double dist = 2 + random.nextDouble() * 3;
        Vec3 pos = player.position().add(
                Math.cos(angle) * dist,
                0,
                Math.sin(angle) * dist
        );

        SoundEvent sound = switch (random.nextInt(4)) {
            case 0 -> ModSounds.KAUAN_WHISPER.get();
            case 1 -> ModSounds.KAUAN_LAUGH.get();
            case 2 -> SoundEvents.SCULK_SHRIEKER_SHRIEK;
            default -> SoundEvents.AMBIENT_CAVE.get();
        };

        float vol = 0.3f + random.nextFloat() * 0.4f;
        level().playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.HOSTILE, vol, 0.7f + random.nextFloat() * 0.6f);

        server().sendParticles(ParticleTypes.SCULK_SOUL, pos.x, pos.y + 0.5, pos.z, 3, 0.1, 0.1, 0.1, 0.02);
    }

    private void doMicroTeleportBehind(Player player) {
        Vec3 behind = player.position().subtract(player.getLookAngle().normalize().scale(8 + random.nextDouble() * 4));
        behind = behind.add((random.nextDouble() - 0.5) * 6, 0, (random.nextDouble() - 0.5) * 6);
        BlockPos pos = findGround(BlockPos.containing(behind));
        if (pos == null) return;

        server().sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 10, 0.5, 0.5, 0.5, 0.05);
        teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        server().sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 1, getZ(), 8, 0.3, 0.3, 0.3, 0.05);
    }

    private void doTorchExtinguish(Player player) {
        BlockPos center = blockPosition();
        for (int x = -5; x <= 5; x++)
            for (int z = -5; z <= 5; z++)
                for (int y = -2; y <= 2; y++) {
                    BlockPos pos = center.offset(x, y, z);
                    BlockState state = level().getBlockState(pos);
                    if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) ||
                            state.is(Blocks.LANTERN) || state.is(Blocks.CANDLE)) {
                        level().destroyBlock(pos, false);
                        level().playSound(null, pos.getX(), pos.getY(), pos.getZ(),
                                SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1, 1);
                        doDisappearTeleport(player);
                        return;
                    }
                }
    }

    private void doDisappearTeleport(Player player) {
        server().sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 20, 0.5, 0.5, 0.5, 0.1);
        server().sendParticles(ParticleTypes.SCULK_SOUL, getX(), getY() + 1, getZ(), 15, 0.5, 0.5, 0.5, 0.1);
        setInvisible(true);
        stalkPhase = StalkPhase.DISAPPEARED;

        Vec3 farPos = player.position().add(
                (random.nextDouble() - 0.5) * 40,
                0,
                (random.nextDouble() - 0.5) * 40
        );
        BlockPos ground = findGround(BlockPos.containing(farPos));
        if (ground != null) {
            teleportTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
            setTarget(null);
        } else {
            // Clean despawn instead of hiding at y=-100
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 20, 0.5, 0.5, 0.5, 0.1);
            }
            discard();
        }
    }

    private void doWallMarks(Player player) {
        if (wallMarkCooldown > 0) return;
        wallMarkCooldown = 30;

        Vec3 toPlayer = player.position().subtract(position()).normalize();
        for (int i = 0; i < 4; i++) {
            BlockPos check = blockPosition().offset(
                    (int) (toPlayer.x * (2 + i)),
                    0,
                    (int) (toPlayer.z * (2 + i))
            );
            BlockState state = level().getBlockState(check);
            if (state.isSolid() && !state.isAir()) {
                server().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        check.getX() + 0.5, check.getY() + 0.5, check.getZ() + 0.5,
                        5, 0.2, 0.3, 0.2, 0.02);
                server().sendParticles(ParticleTypes.SCULK_SOUL,
                        check.getX() + 0.5, check.getY() + 1, check.getZ() + 0.5,
                        3, 0.1, 0.1, 0.1, 0.01);
                break;
            }
        }
    }

    private void tryOpenDoor(Player player) {
        Vec3 toPlayer = player.position().subtract(position()).normalize();
        for (int i = 1; i <= 3; i++) {
            BlockPos pos = blockPosition().offset(
                    (int) (toPlayer.x * i), 0, (int) (toPlayer.z * i));
            BlockState state = level().getBlockState(pos);
            if (state.getBlock() instanceof DoorBlock && !state.getValue(DoorBlock.OPEN)) {
                level().setBlock(pos, state.setValue(DoorBlock.OPEN, true), 3);
                level().playSound(null, pos.getX(), pos.getY(), pos.getZ(),
                        SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.5f, 0.8f);

                if (random.nextFloat() < 0.3f && distanceTo(player) > 8) {
                    getNavigation().moveTo(pos.getX(), pos.getY(), pos.getZ(), 0.4);
                }
                break;
            }
        }
    }

    private boolean isInInteractableBed(Player player) {
        if (!player.isSleeping()) return false;
        if (distanceTo(player) > 12) return false;
        return hasLineOfSight(player);
    }

    private void cancelSleep(Player player) {
        if (hasSleptNearby) return;
        hasSleptNearby = true;

        player.stopSleeping();
        player.displayClientMessage(
                net.minecraft.network.chat.Component.translatable("block.minecraft.bed.no_sleep"), true);

        level().playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.KAUAN_WHISPER.get(), SoundSource.HOSTILE, 0.5f, 0.5f);

        doMicroTeleportBehind(player);

        if (player instanceof ServerPlayer sp) {
            if (!ModConfig.ACCESSIBILITY.reducedDarkness.get()) {
                sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
            }
        }
    }

    private void doLightRetreat(Player player) {
        Vec3 away = position().subtract(player.position()).normalize();
        Vec3 darkSpot = position().add(away.scale(8));
        BlockPos ground = findGround(BlockPos.containing(darkSpot));
        if (ground != null) {
            server().sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            teleportTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
            stalkPhase = StalkPhase.FLEEING;
            setTarget(null);
        }
    }

    private BlockPos findGround(BlockPos pos) {
        Level level = level();
        for (int y = pos.getY(); y > pos.getY() - 10; y--) {
            BlockPos check = new BlockPos(pos.getX(), y, pos.getZ());
            BlockState below = level.getBlockState(check.below());
            BlockState at = level.getBlockState(check);
            if (!below.isAir() && at.isAir() && level.getBlockState(check.above()).isAir()) {
                return check;
            }
        }
        return null;
    }

    public void playStalkSound() {
        if (!level().isClientSide && random.nextInt(3) == 0) {
            playSound(ModSounds.KAUAN_STALK.get(), 0.6f, 0.7f + random.nextFloat() * 0.6f);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() { return ModSounds.KAUAN_AMBIENT.get(); }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Player) {
            lookTimer = 0;
            stalkPhase = StalkPhase.FLEEING;
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 15, 0.5, 0.5, 0.5, 0.1);
            }
            setInvisible(true);
            setTarget(null);
            // Clean despawn instead of hiding at y=-100
            discard();
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof Player player) {
            if (!ModConfig.ACCESSIBILITY.reducedDarkness.get()) {
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
            }
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, false, false));
        }
        if (hurt) {
            server().sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1, getZ(), 10, 0.5, 0.5, 0.5, 0.05);
            stalkPhase = StalkPhase.FLEEING;
            setTarget(null);
        }
        return hurt;
    }

    @Override public boolean isPushable() { return false; }

    public static boolean checkKauanSpawnRules(EntityType<? extends Monster> type, LevelAccessor level,
                                                MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWN_EGG)
            return true;
        if (ModConfig.DIRECTOR.enabled.get() && reason == MobSpawnType.NATURAL) return false;
        if (!ModConfig.KAUAN.enabled.get()) return false;
        return level.getBrightness(LightLayer.BLOCK, pos) < 7 &&
                level.getBlockState(pos.below()).isSolid();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 10, state -> {
            if (isInvisible() || stalkPhase == StalkPhase.DISAPPEARED) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.kauan_dweller.disappear", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (stalkPhase == StalkPhase.FROZEN) {
                // The freeze is the signature "it knows you are looking" beat — give it
                // its own pose instead of reusing the slow stalk cycle.
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.kauan_dweller.being_watched_frozen", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (stalkPhase == StalkPhase.RAGE) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.kauan_dweller.rage", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (this.swinging) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.kauan_dweller.attack", Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }
            if (state.isMoving()) {
                // GeckoLib's limbSwingAmount saturates at 1.0 for any movement above
                // ~0.25 blocks/tick, so it cannot separate a walk from a run. Fleeing
                // is the one genuinely fast state (goal speed 1.5), so use that.
                String anim = stalkPhase == StalkPhase.FLEEING
                        ? "animation.kauan_dweller.run"
                        : "animation.kauan_dweller.walk";
                state.getController().setAnimation(RawAnimation.begin().then(anim, Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (getTarget() != null && stalkPhase == StalkPhase.STALKING) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.kauan_dweller.stalk", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            state.getController().setAnimation(
                    RawAnimation.begin().then("animation.kauan_dweller.idle", Animation.LoopType.LOOP));
            return PlayState.CONTINUE;
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public double getTick(Object o) { return tickCount; }

    @Override
    public void die(DamageSource source) {
        // Drop Kauan Veil Fragment (rare)
        if (random.nextFloat() < 0.3f) {
            spawnAtLocation(ModItems.KAUAN_VEIL_FRAGMENT.get());
        }
        super.die(source);
    }
}
