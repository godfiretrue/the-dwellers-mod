package com.dwellers.mod.entity;

import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.entity.ai.AmbushGoal;
import com.dwellers.mod.registration.ModItems;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class EnzoDwellerEntity extends Monster implements GeoAnimatable {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public enum AmbushPhase { STALKING, CIRCLING, HIDING, SETUP, READY, ATTACKING, FLEEING, RETREAT }
    private AmbushPhase ambushPhase = AmbushPhase.STALKING;
    private int fleeCooldown = 0;
    private boolean hasAttacked = false;
    private boolean attackMissed = false;
    private int retreatTimer = 0;
    private int distractedTimer = 0;
    private int headTrembleTimer = 0;
    private int clawSoundCooldown = 0;

    public EnzoDwellerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setMaxUpStep(1.0f);
        // The shared AttributeSupplier is built before config values are read;
        // apply the configured stats to this entity instance instead.
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                12.0 * ModConfig.ENZO.healthMultiplier.get());
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                0.50 * ModConfig.ENZO.speedMultiplier.get());
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(
                4.0 * ModConfig.ENZO.damageMultiplier.get());
        this.setHealth(this.getMaxHealth());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12.0)
                .add(Attributes.MOVEMENT_SPEED, 0.50)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.ATTACK_SPEED, 2.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new AmbushGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.5));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, true,
                e -> !(e instanceof FranciscoDwellerEntity || e instanceof KauanDwellerEntity || e instanceof EnzoDwellerEntity)));
    }

    public void setAmbushPhase(AmbushPhase p) { this.ambushPhase = p; }
    public AmbushPhase getAmbushPhase() { return ambushPhase; }
    public boolean canAttack() { return !hasAttacked && fleeCooldown <= 0; }
    public boolean hasMissed() { return attackMissed; }
    public void resetAttack() { hasAttacked = false; attackMissed = false; }

    public boolean isPlayerDistracted(Player player) {
        if (player.isUsingItem()) return true;
        if (player.isCrouching() && !player.isCreative()) return true;
        if (player.swinging) return true;
        if (player.getHealth() < player.getMaxHealth() * 0.5f) return true;
        return false;
    }

    public boolean hasLineOfSight(Player player) {
        Vec3 from = player.getEyePosition();
        Vec3 to = position().add(0, getEyeHeight(), 0);
        ClipContext ctx = new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null);
        BlockHitResult result = level().clip(ctx);
        return result.getType() == BlockHitResult.Type.MISS;
    }

    public boolean isPlayerLookingAtMe(Player player) {
        if (!hasLineOfSight(player)) return false;
        Vec3 lookVec = player.getLookAngle().normalize();
        Vec3 toEntity = position().subtract(player.position()).normalize();
        return lookVec.dot(toEntity) > 0.3;
    }

    public Vec3 findCoverSpot(LivingEntity player) {
        Vec3 toPlayer = player.position().subtract(position()).normalize();
        for (int i = 1; i <= 4; i++) {
            Vec3 test = position().add(toPlayer.scale(-i * 3));
            BlockPos pos = BlockPos.containing(test);
            BlockPos between = BlockPos.containing(
                    (position().x + test.x) / 2,
                    (position().y + test.y) / 2,
                    (position().z + test.z) / 2
            );
            BlockState state = level().getBlockState(between);
            if (state.isSolid()) return test;
            if (level().getBlockState(pos.below()).isSolid()) return test;
        }
        return null;
    }

    @Override
    public void tick() {
        super.tick();
        if (fleeCooldown > 0) fleeCooldown--;
        if (retreatTimer > 0) retreatTimer--;
        if (headTrembleTimer > 0) headTrembleTimer--;
        if (clawSoundCooldown > 0) clawSoundCooldown--;

        if (level().isClientSide) return;

        if (getTarget() instanceof Player player) {
            double dist = distanceTo(player);
            boolean looking = isPlayerLookingAtMe(player);
            boolean los = hasLineOfSight(player);
            boolean bright = level().getBrightness(LightLayer.BLOCK, blockPosition()) > 7;
            boolean inDeepDark = level().getBrightness(LightLayer.BLOCK, blockPosition()) < 3 && !level().canSeeSky(blockPosition());

            if (bright && ambushPhase != AmbushPhase.FLEEING && ambushPhase != AmbushPhase.RETREAT) {
                doFlee(player);
                return;
            }

            if (looking && dist < 5 && ambushPhase != AmbushPhase.FLEEING) {
                addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 1, false, false));
                addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 20, 0, false, false));
            }

            // Cave bonuses: faster, stronger in deep dark
            if (inDeepDark) {
                addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 2, false, false));
                addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1, false, false));
                addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 20, 0, false, false));
                if (dist < 12 && random.nextInt(40) == 0 && !hasAttacked) {
                    level().playSound(null, player.getX(), player.getY(), player.getZ(),
                            ModSounds.ENZO_BREATHE.get(), SoundSource.HOSTILE, 0.4f, 0.5f);
                }
            } else if (!los && !bright) {
                addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20, 1, false, false));
                addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 20, 0, false, false));
            }

            // Cave echo sounds
            if (inDeepDark && tickCount % 200 == 0 && dist < 20) {
                level().playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.AMBIENT_CAVE.get(), SoundSource.HOSTILE, 0.3f, 0.5f);
            }

            if (dist < 15 && !looking && !hasAttacked && headTrembleTimer <= 0 && random.nextInt(20) == 0) {
                headTrembleTimer = 15;
                level().playSound(null, getX(), getY(), getZ(),
                        ModSounds.ENZO_BREATHE.get(), SoundSource.HOSTILE, 0.3f, 1.3f + random.nextFloat() * 0.3f);
            }

            if (clawSoundCooldown <= 0 && isSprinting() && onGround()) {
                clawSoundCooldown = 6;
                level().playSound(null, getX(), getY(), getZ(),
                        SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 0.2f, 0.4f);
            }

            if (ambushPhase == AmbushPhase.RETREAT && retreatTimer <= 0) {
                ambushPhase = AmbushPhase.STALKING;
                hasAttacked = false;
                attackMissed = false;
            }

            boolean isCrawlSpace = checkCrawlSpace();
            if (isCrawlSpace) {
                setPose(Pose.SWIMMING);
                setSpeed(0.55f);
            } else {
                setPose(Pose.STANDING);
            }
        }
    }

    private boolean checkCrawlSpace() {
        BlockPos headPos = blockPosition().above(1);
        return level().getBlockState(headPos).isSolid();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (hasAttacked) return false;

        boolean hurt = super.doHurtTarget(target);
        hasAttacked = true;
        attackMissed = !hurt;

        if (hurt) {
            float heal = Math.min(2.0f, getMaxHealth() - getHealth());
            heal(heal);

            if (target instanceof Player player) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, false));
            }
        }

        int retreatTime = 160 + random.nextInt(140);
        retreatTimer = retreatTime;
        fleeCooldown = attackMissed ? retreatTime / 2 : retreatTime;
        ambushPhase = AmbushPhase.RETREAT;

        doSmokeFlee(target, attackMissed);
        return hurt;
    }

    private void doSmokeFlee(Entity target, boolean missed) {
        Vec3 fleeDir = position().subtract(target.position()).normalize();
        fleeDir = fleeDir.add((random.nextDouble() - 0.5) * 0.5, 0.3, (random.nextDouble() - 0.5) * 0.5);
        double speed = missed ? 2.0 : 1.5;

        setDeltaMovement(getDeltaMovement().add(fleeDir.scale(speed)));
        getNavigation().moveTo(
                getX() + fleeDir.x * 20 + (random.nextDouble() - 0.5) * 10,
                getY(),
                getZ() + fleeDir.z * 20 + (random.nextDouble() - 0.5) * 10,
                speed
        );

        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.5, getZ(),
                    missed ? 12 : 8, 0.3, 0.3, 0.3, 0.03);
        }
        setTarget(null);
    }

    public void doFlee(LivingEntity target) {
        hasAttacked = true;
        fleeCooldown = 40;
        doSmokeFlee(target, false);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player && !hasAttacked) {
            hasAttacked = true;
            fleeCooldown = 60;
            doSmokeFlee((Entity) source.getEntity(), false);
            return super.hurt(source, amount * 1.5f);
        }
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (getTarget() != null && random.nextInt(8) == 0 && !hasAttacked) {
            return ModSounds.ENZO_BREATHE.get();
        }
        return ModSounds.ENZO_AMBIENT.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) { return ModSounds.ENZO_HURT.get(); }

    public static boolean checkEnzoSpawnRules(EntityType<? extends Monster> type, LevelAccessor level,
                                               MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWN_EGG)
            return true;
        if (ModConfig.DIRECTOR.enabled.get() && reason == MobSpawnType.NATURAL) return false;
        if (!ModConfig.ENZO.enabled.get()) return false;
        return level.getBrightness(LightLayer.BLOCK, pos) < 7 &&
                level.getBlockState(pos.below()).isSolid() &&
                level.getRawBrightness(pos, 0) < 6;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5, state -> {
            // Retreat has its own gait — folding it into "disappear" hid the fact that
            // the dweller is still visible and backing away.
            if (ambushPhase == AmbushPhase.RETREAT) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.retreat", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (hasAttacked || ambushPhase == AmbushPhase.FLEEING) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.disappear", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (headTrembleTimer > 8) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.ambush_lunge", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (ambushPhase == AmbushPhase.READY || headTrembleTimer > 0) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.ambush_lunge", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (this.swinging) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.attack", Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }
            // A wounded dweller that is still hunting switches to a frantic gait.
            if (getTarget() != null && getHealth() < getMaxHealth() * 0.3f) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.rage", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (state.isMoving()) {
                // GeckoLib's limbSwingAmount saturates at 1.0 for any movement above
                // ~0.25 blocks/tick, so it cannot separate a walk from a run. The speed
                // potion (deep dark / no line of sight) marks the genuinely fast state.
                String anim;
                if (hasEffect(MobEffects.MOVEMENT_SPEED)) {
                    anim = "animation.enzo_dweller.run";
                } else {
                    anim = getTarget() != null ? "animation.enzo_dweller.stalk" : "animation.enzo_dweller.walk";
                }
                state.getController().setAnimation(RawAnimation.begin().then(anim, Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (getTarget() != null && !hasAttacked) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.enzo_dweller.disappear", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            state.getController().setAnimation(
                    RawAnimation.begin().then("animation.enzo_dweller.idle", Animation.LoopType.LOOP));
            return PlayState.CONTINUE;
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public double getTick(Object o) { return tickCount; }

    @Override
    public void die(DamageSource source) {
        // Drop Enzo Claw Shard (rare)
        if (random.nextFloat() < 0.35f) {
            spawnAtLocation(ModItems.ENZO_CLAW_SHARD.get());
        }
        super.die(source);
    }
}
