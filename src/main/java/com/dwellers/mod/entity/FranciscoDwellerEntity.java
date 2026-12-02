package com.dwellers.mod.entity;

import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.entity.ai.BossGoal;
import com.dwellers.mod.entity.ai.BreakBlockGoal;
import com.dwellers.mod.registration.ModItems;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class FranciscoDwellerEntity extends Monster implements GeoAnimatable {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    // Normal state fields
    private boolean isRaging = false;
    private int rageCooldown = 0;
    private int slamCooldown = 0;
    private int destructiveSlamAnimTicks = 0;
    private int stepCounter = 0;
    private int roarCooldown = 0;
    private int weaknessTicks = 0;
    private int narrowSpaceTimer = 0;
    private int entranceBreakTimer = 0;
    private BlockPos lastTargetPos;

    // Boss state
    private static final EntityDataAccessor<Integer> BOSS_STATE =
            SynchedEntityData.defineId(FranciscoDwellerEntity.class, EntityDataSerializers.INT);
    public enum BossState {
        NORMAL(0), TRANSFORMING(1), BOSS(2), FINAL_RAGE(3), DEAD(4);
        final int id;
        BossState(int id) { this.id = id; }
        public static BossState fromId(int id) {
            for (BossState s : values()) if (s.id == id) return s;
            return NORMAL;
        }
    }

    private int transformTimer = 0;
    private static final int TRANSFORM_DURATION = 100; // 5 seconds

    // Boss attack cooldowns
    private int bossSlamCooldown = 0;
    private int bossRootCageCooldown = 0;
    private int bossShockwaveCooldown = 0;
    private int bossDebrisCooldown = 0;
    private int bossRoarCooldown = 0;
    private int bossAttackCooldown = 0;
    private int bossAttackAnimationTimer = 0;

    // Core system
    private static final EntityDataAccessor<Integer> ACTIVE_CORES =
            SynchedEntityData.defineId(FranciscoDwellerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BOSS_ATTACK_ANIMATION =
            SynchedEntityData.defineId(FranciscoDwellerEntity.class, EntityDataSerializers.INT);
    private static final int CORES_TOTAL = 4;
    private int[] coreHealth = {60, 60, 60, 60};
    private static final int CORE_MAX_HEALTH = 60;
    private int coreBreakStunTimer = 0;

    // Boss music tracking
    private boolean musicStarted = false;
    private BossState lastMusicState = BossState.NORMAL;

    // Anti-cheese tracking
    private BlockPos arenaOrigin = null;
    private int resetWarningTimer = 0;
    private int hideTimer = 0;
    private int pillarTimer = 0;

    // Recovery window after heavy attacks
    private int bossRecoveryTicks = 0;

    private final ServerBossEvent bossEvent = new ServerBossEvent(
            Component.translatable("boss.the_dwellers.worldroot_colossus"),
            BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.PROGRESS
    );

    public FranciscoDwellerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setMaxUpStep(1.5f);
        // The shared AttributeSupplier is built before the config file is read,
        // so configured stats have to be applied to each entity instance.
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(
                120.0 * ModConfig.FRANCISCO.healthMultiplier.get());
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                0.28 * ModConfig.FRANCISCO.speedMultiplier.get());
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(
                15.0 * ModConfig.FRANCISCO.damageMultiplier.get());
        this.setHealth(this.getMaxHealth());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 120.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 15.0)
                .add(Attributes.FOLLOW_RANGE, 80.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 3.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BOSS_STATE, BossState.NORMAL.id);
        this.entityData.define(ACTIVE_CORES, CORES_TOTAL);
        this.entityData.define(BOSS_ATTACK_ANIMATION, 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new BossGoal(this));
        this.goalSelector.addGoal(2, new BreakBlockGoal(this));
        this.goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true) {
            @Override protected double getAttackReachSqr(LivingEntity target) { return 9.0; }
        });
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.7));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 40.0f));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, true,
                e -> !(e instanceof FranciscoDwellerEntity || e instanceof KauanDwellerEntity || e instanceof EnzoDwellerEntity)));
    }

    // === BOSS STATE API ===

    public BossState getBossState() { return BossState.fromId(entityData.get(BOSS_STATE)); }
    public void setBossState(BossState state) { entityData.set(BOSS_STATE, state.id); }
    public boolean isBossForm() { return getBossState() == BossState.BOSS || getBossState() == BossState.FINAL_RAGE; }
    public boolean isTransforming() { return getBossState() == BossState.TRANSFORMING; }
    public boolean isBossActive() { return isTransforming() || isBossForm() || getBossState() == BossState.DEAD; }
    public int getBossAttackAnimation() { return entityData.get(BOSS_ATTACK_ANIMATION); }
    private void triggerBossAttackAnimation(int id, int durationTicks) {
        entityData.set(BOSS_ATTACK_ANIMATION, id);
        bossAttackAnimationTimer = durationTicks;
    }
    private String getBossAttackAnimationName() {
        return switch (getBossAttackAnimation()) {
            case 1 -> "animation.francisco_dweller_boss.boss_melee_combo";
            // Early boss phase uses the lighter singles; final rage escalates to
            // the double slam / stomp variants (IDs 2 and 3) below.
            case 2 -> "animation.francisco_dweller_boss.boss_double_slam";
            case 3 -> "animation.francisco_dweller_boss.boss_stomp_shockwave";
            case 4 -> "animation.francisco_dweller_boss.boss_roar";
            case 5 -> "animation.francisco_dweller_boss.boss_root_cage";
            case 6 -> "animation.francisco_dweller_boss.boss_slam";
            case 7 -> "animation.francisco_dweller_boss.boss_shockwave";
            default -> null;
        };
    }

    public int getActiveCoreCount() { return entityData.get(ACTIVE_CORES); }
    public boolean hasActiveCores() { return getActiveCoreCount() > 0; }

    public void setRaging(boolean raging) { this.isRaging = raging; }
    public boolean isRaging() { return isRaging; }
    public boolean isWeak() { return weaknessTicks > 0; }

    // === TRANSFORMATION LOGIC ===

    public void tryTransform() {
        if (!ModConfig.FRANCISCO_BOSS.enabled.get()) return;
        if (isBossActive()) return;
        if (tickCount < 400) return; // must be alive 20+ seconds
        if (getHealth() / getMaxHealth() > 0.4f) return;

        if (ModConfig.FRANCISCO_BOSS.requiresFullMoon.get()) {
            if (!(level() instanceof ServerLevel sl) || sl.getMoonPhase() != 0) return;
        }

        startTransform();
    }

    public void forceTransform() {
        if (!ModConfig.FRANCISCO_BOSS.enabled.get()) return;
        if (isBossActive()) return;
        startTransform();
    }

    private void startTransform() {
        setBossState(BossState.TRANSFORMING);
        transformTimer = 0;
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        playSound(ModSounds.FRANCISCO_BOSS_TRANSFORM.get(), 6.0f, 0.8f);

        Level level = level();
        if (level instanceof ServerLevel server) {
            // Push nearby players back
            AABB pushArea = getBoundingBox().inflate(12, 4, 12);
            for (Entity e : server.getEntities(this, pushArea)) {
                if (e instanceof Player player && e.isAlive()) {
                    Vec3 dir = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ()).normalize();
                    player.push(dir.x * 3.0, 0.8, dir.z * 3.0);
                    player.hurtMarked = true;
                    // The witness advancement has an impossible vanilla trigger,
                    // so it must be granted here when a player sees the change.
                    if (player instanceof ServerPlayer sp) {
                        awardMilestone(sp, "witness_francisco_boss");
                    }
                }
            }

            // Ground explosion + massive smoke burst
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 3, getZ(), 1, 0, 0, 0, 0);
            for (int i = 0; i < 40; i++) {
                server.sendParticles(ParticleTypes.LARGE_SMOKE,
                        getX() + (random.nextDouble() - 0.5) * 6,
                        getY() + 2 + random.nextDouble() * 4,
                        getZ() + (random.nextDouble() - 0.5) * 6,
                        1, 0.3, 0.3, 0.3, 0.02);
            }
            BlockPos ground = blockPosition().below();
            BlockState groundState = level.getBlockState(ground);
            if (!groundState.isAir()) {
                for (int i = 0; i < 20; i++) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState),
                            getX() + (random.nextDouble() - 0.5) * 5,
                            getY() + 0.5,
                            getZ() + (random.nextDouble() - 0.5) * 5,
                            3, 0.3, 0.1, 0.3, 0.03);
                }
            }
        }
        // Record arena origin
        arenaOrigin = blockPosition();
    }

    private void finishTransform() {
        setBossState(BossState.BOSS);
        transformTimer = 0;

        double bossMaxHp = getMaxHealth() * ModConfig.FRANCISCO_BOSS.maxHealth.get();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(bossMaxHp);
        setHealth((float)(bossMaxHp * 0.6));

        getAttribute(Attributes.ARMOR).setBaseValue(ModConfig.FRANCISCO_BOSS.armorWithCores.get());
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(80.0);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);

        for (int i = 0; i < CORES_TOTAL; i++) coreHealth[i] = CORE_MAX_HEALTH;
        entityData.set(ACTIVE_CORES, CORES_TOTAL);

        Level level = level();
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 4, getZ(), 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2, getZ(), 60, 3, 3, 3, 0.05);
        }

        heal(999);
        arenaOrigin = blockPosition();
    }

    // === BOSS ATTACK METHODS ===

    public boolean canBossAttack() { return bossAttackCooldown <= 0 && isBossForm() && getTarget() != null && bossRecoveryTicks <= 0; }

    public void doBossMeleeCombo() {
        if (!(level() instanceof ServerLevel server)) return;
        // Fast melee flurry — minor attack, quick telegraph
        triggerBossAttackAnimation(1, 20);
        // Telegraph: brief pause + growl
        playSound(ModSounds.FRANCISCO_BOSS_ROAR.get(), 4.0f, 1.3f);
        server.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 8, 0.5, 0.3, 0.5, 0.02);

        float dmg = (float)(8.0 * ModConfig.FRANCISCO_BOSS.damageMultiplier.get());
        AABB area = getBoundingBox().inflate(5, 2, 5);
        for (Entity e : server.getEntities(this, area)) {
            if (e instanceof LivingEntity living && e != this && !living.isDeadOrDying()) {
                Vec3 dir = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ()).normalize();
                living.knockback(1.5, dir.x, dir.z);
                living.hurt(damageSources().mobAttack(this), dmg);
            }
        }

        bossAttackCooldown = 15;
    }

    public void doBossGroundSlam() {
        if (!(level() instanceof ServerLevel server)) return;
        triggerBossAttackAnimation(getBossState() == BossState.FINAL_RAGE ? 2 : 6, 60);

        // Telegraph phase: arms raise, ground cracks appear (25 tick warning)
        playSound(ModSounds.FRANCISCO_BOSS_SLAM.get(), 6.0f, 0.5f);
        for (int warnTick = 0; warnTick < 25; warnTick += 5) {
            double progress = warnTick / 25.0;
            int count = 4 + (int)(progress * 8);
            server.sendParticles(ParticleTypes.CRIT,
                    getX() + (random.nextDouble() - 0.5) * 12,
                    getY() + 0.2,
                    getZ() + (random.nextDouble() - 0.5) * 12,
                    count, 0.5, 0, 0.5, 0.02);
            BlockPos gp = blockPosition().below();
            BlockState gs = level().getBlockState(gp);
            if (!gs.isAir()) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, gs),
                        getX() + (random.nextDouble() - 0.5) * 10,
                        getY() + 0.1,
                        getZ() + (random.nextDouble() - 0.5) * 10,
                        3, 0.4, 0, 0.4, 0.02);
            }
        }

        // Impact phase
        playSound(ModSounds.FRANCISCO_BOSS_SLAM.get(), 8.0f, 0.8f + random.nextFloat() * 0.2f);
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 80, 6, 2, 6, 0.12);
        for (int i = 0; i < 40; i++) {
            BlockPos groundPos = blockPosition().offset(
                    (int)(random.nextDouble() - 0.5) * 10, -1, (int)(random.nextDouble() - 0.5) * 10);
            BlockState ground = level().getBlockState(groundPos);
            if (!ground.isAir()) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                        getX() + (random.nextDouble() - 0.5) * 12,
                        getY() + 0.3,
                        getZ() + (random.nextDouble() - 0.5) * 12,
                        5, 0.6, 0.1, 0.6, 0.03);
            }
        }

        float dmg = (float)(15.0 * ModConfig.FRANCISCO_BOSS.damageMultiplier.get());
        AABB area = getBoundingBox().inflate(8, 3, 8);
        for (Entity e : server.getEntities(this, area)) {
            if (e instanceof LivingEntity living && e != this && !living.isDeadOrDying()) {
                double distance = distanceTo(living);
                double falloff = 1.0 - (distance / 8.0);
                falloff = Math.max(0.2, falloff);
                Vec3 dir = new Vec3(living.getX() - getX(), 0, living.getZ() - getZ()).normalize();
                living.knockback(3.0 * falloff, dir.x, dir.z);
                living.hurt(damageSources().mobAttack(this), (float)(dmg * falloff));
            }
        }

        if (ModConfig.FRANCISCO_BOSS.griefing.get()) {
            breakBossBlocks(server, 6, ModConfig.FRANCISCO_BOSS.maxBlocksPerAttack.get());
        }

        // Recovery window
        bossRecoveryTicks = 20;

        bossSlamCooldown = 160 + random.nextInt(120);
        bossAttackCooldown = 40;
    }

    public void doBossRootCage() {
        if (!(level() instanceof ServerLevel server)) return;
        triggerBossAttackAnimation(5, 50);

        LivingEntity target = getTarget();
        if (!(target instanceof Player player) || target.distanceTo(this) > 20) {
            bossRootCageCooldown = 60;
            bossAttackCooldown = 20;
            return;
        }

        // Telegraph: dark root particles rise around target
        playSound(ModSounds.FRANCISCO_ROOT_CAGE.get(), 4.0f, 0.7f);
        BlockPos targetPos = player.blockPosition();
        for (int i = 0; i < 20; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 2.5 + random.nextDouble() * 1.5;
            double px = targetPos.getX() + 0.5 + Math.cos(angle) * radius;
            double pz = targetPos.getZ() + 0.5 + Math.sin(angle) * radius;
            server.sendParticles(ParticleTypes.WARPED_SPORE, px, targetPos.getY() + 0.5, pz,
                    4, 0.2, 0.5, 0.2, 0.02);
            server.sendParticles(ParticleTypes.END_ROD, px, targetPos.getY() + 1.5, pz,
                    2, 0.1, 0.3, 0.1, 0.01);
        }

        // Trap applies effects after brief delay
        // Effects last 100 ticks, player can escape by moving 4+ blocks away
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1, false, false));
        if (!ModConfig.ACCESSIBILITY.reducedDarkness.get()) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        }

        // Visual root cage (particles only — no block placement)
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            double radius = 2.0 + random.nextDouble() * 1.0;
            double px = targetPos.getX() + 0.5 + Math.cos(angle) * radius;
            double pz = targetPos.getZ() + 0.5 + Math.sin(angle) * radius;
            // Rising root particle effect
            for (int h = 0; h < 3; h++) {
                server.sendParticles(ParticleTypes.WARPED_SPORE,
                        px, targetPos.getY() + h * 0.5, pz,
                        2, 0.1, 0.1, 0.1, 0.01);
            }
        }

        server.sendParticles(ParticleTypes.LARGE_SMOKE,
                targetPos.getX() + 0.5, targetPos.getY() + 1, targetPos.getZ() + 0.5,
                30, 2.5, 1, 2.5, 0.05);

        bossRootCageCooldown = 320 + random.nextInt(180);
        bossAttackCooldown = 80;
    }

    public void doBossShockwave() {
        if (!(level() instanceof ServerLevel server)) return;
        triggerBossAttackAnimation(getBossState() == BossState.FINAL_RAGE ? 3 : 7, 38);

        // Telegraph: boss stomps, ground pulse particles
        playSound(ModSounds.FRANCISCO_SHOCKWAVE.get(), 6.0f, 0.6f);
        for (int i = 0; i < 10; i++) {
            server.sendParticles(ParticleTypes.POOF,
                    getX() + (random.nextDouble() - 0.5) * 4,
                    getY() + 0.2,
                    getZ() + (random.nextDouble() - 0.5) * 4,
                    3, 0.3, 0, 0.3, 0);
        }

        float dmg = (float)(10.0 * ModConfig.FRANCISCO_BOSS.damageMultiplier.get());

        // Expanding rings — players can jump to avoid ground-level damage
        for (int ring = 0; ring < 6; ring++) {
            double ringRadius = 2.0 + ring * 1.5;
            for (int angle = 0; angle < 16; angle++) {
                double a = angle * Math.PI / 8;
                double px = getX() + Math.cos(a) * ringRadius;
                double pz = getZ() + Math.sin(a) * ringRadius;
                server.sendParticles(ring % 2 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.POOF,
                        px, getY() + 0.3, pz, 2, 0.2, 0, 0.2, 0);
            }
        }

        AABB area = getBoundingBox().inflate(8, 2, 8);
        for (Entity e : server.getEntities(this, area)) {
            if (e instanceof LivingEntity living && e != this && !living.isDeadOrDying()) {
                double dist = distanceTo(living);
                // Players on ground take full damage; jumping reduces it
                double heightBonus = living.onGround() ? 1.0 : 0.4;
                double falloff = 1.0 - (dist / 8.0);
                falloff = Math.max(0.15, falloff);
                float finalDmg = (float)(dmg * falloff * heightBonus);
                if (finalDmg > 1) {
                    living.hurt(damageSources().mobAttack(this), finalDmg);
                }
                living.push((living.getX() - getX()) * 0.3 * falloff, 0.3 * falloff, (living.getZ() - getZ()) * 0.3 * falloff);
            }
        }

        // Recovery window
        bossRecoveryTicks = 15;

        bossShockwaveCooldown = 200 + random.nextInt(160);
        bossAttackCooldown = 60;
    }

    public void doBossFallingDebris() {
        if (!(level() instanceof ServerLevel server)) return;
        triggerBossAttackAnimation(1, 52);

        if (!(getTarget() instanceof Player target)) {
            bossDebrisCooldown = 60;
            bossAttackCooldown = 20;
            return;
        }

        // Telegraph phase: mark danger zones with ground glow + sky cracks (35 tick warning)
        playSound(ModSounds.FRANCISCO_DEBRIS_FALL.get(), 5.0f, 0.5f);
        BlockPos[] dangerZones = new BlockPos[6];
        for (int i = 0; i < 6; i++) {
            double offsetX = (random.nextDouble() - 0.5) * 16;
            double offsetZ = (random.nextDouble() - 0.5) * 16;
            BlockPos zonePos = BlockPos.containing(
                    target.getX() + offsetX,
                    target.getY(),
                    target.getZ() + offsetZ);
            dangerZones[i] = zonePos;

            // Ground warning: soul fire + glow
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    zonePos.getX() + 0.5, zonePos.getY() + 0.1, zonePos.getZ() + 0.5,
                    5, 0.8, 0, 0.8, 0.01);
            server.sendParticles(ParticleTypes.END_ROD,
                    zonePos.getX() + 0.5, zonePos.getY() + 6, zonePos.getZ() + 0.5,
                    8, 0.6, 0.3, 0.6, 0.02);
        }

        // Schedule impact via delayed task simulation (we use animation timer as delay)
        // The animation length gives the player time to move

        // Impact phase
        playSound(ModSounds.FRANCISCO_DEBRIS_FALL.get(), 6.0f, 0.9f);
        for (BlockPos hitPos : dangerZones) {
            if (hitPos == null) continue;
            if (hitPos.distSqr(target.blockPosition()) > 64) continue;

            float dist = (float) Math.sqrt(hitPos.distSqr(target.blockPosition()));
            float debrisDmg = (float)(10.0 * ModConfig.FRANCISCO_BOSS.damageMultiplier.get() * (1.0 - dist / 8.0));
            if (debrisDmg > 2) {
                target.hurt(damageSources().mobAttack(this), debrisDmg);
            }

            server.sendParticles(ParticleTypes.EXPLOSION, hitPos.getX(), hitPos.getY() + 0.5, hitPos.getZ(),
                    3, 0.4, 0, 0.4, 0.02);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, hitPos.getX(), hitPos.getY(), hitPos.getZ(),
                    10, 0.6, 0, 0.6, 0.03);
            BlockState ground = level().getBlockState(hitPos.below());
            if (!ground.isAir()) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                        hitPos.getX(), hitPos.getY() + 0.1, hitPos.getZ(), 6, 0.4, 0.1, 0.4, 0.03);
            }
        }

        if (ModConfig.FRANCISCO_BOSS.griefing.get()) {
            breakBossBlocks(server, 4, ModConfig.FRANCISCO_BOSS.maxBlocksPerAttack.get());
        }

        // Recovery window
        bossRecoveryTicks = 20;

        bossDebrisCooldown = 360 + random.nextInt(240);
        bossAttackCooldown = 50;
    }

    public void doBossRoar() {
        if (!(level() instanceof ServerLevel server)) return;
        triggerBossAttackAnimation(4, 48);

        // Telegraph: boss rears back, intake breath, flash
        playSound(ModSounds.FRANCISCO_BOSS_ROAR.get(), 7.0f, 0.4f);
        server.sendParticles(ParticleTypes.FLASH, getX(), getY() + 4, getZ(), 1, 0, 0, 0, 0);
        server.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 5, getZ(), 5, 1, 1, 1, 0.01);

        // Impact: roar expands outward
        playSound(ModSounds.FRANCISCO_BOSS_ROAR.get(), 10.0f, 0.8f);
        server.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 5, getZ(), 20, 3, 2, 3, 0.02);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 6, getZ(), 50, 4, 3, 4, 0.06);
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2;
            server.sendParticles(ParticleTypes.POOF,
                    getX() + Math.cos(angle) * 3, getY() + 4, getZ() + Math.sin(angle) * 3,
                    8, 0.5, 0.3, 0.5, 0.02);
        }

        AABB area = getBoundingBox().inflate(20, 6, 20);
        for (Entity e : server.getEntities(this, area)) {
            if (e instanceof Player player && !player.isDeadOrDying()) {
                double dist = distanceTo(player);
                if (dist < 20) {
                    int duration = (int)(100 * (1.0 - dist / 20.0));
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(40, duration), 2, false, false));
                    player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Math.max(40, duration), 1, false, false));
                    if (!ModConfig.ACCESSIBILITY.reducedDarkness.get()) {
                        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, Math.max(60, duration), 0, false, false));
                    }
                }
            }
        }

        if (ModConfig.FRANCISCO_BOSS.griefing.get()) {
            extinguishNearbyTorches();
        }

        // Recovery window (roar has longer recovery)
        bossRecoveryTicks = 30;

        bossRoarCooldown = 500 + random.nextInt(300);
        bossAttackCooldown = 80;
    }

    /** Server operators can disable all mob block damage with the vanilla gamerule. */
    private boolean canGrief() {
        return level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private void breakBossBlocks(ServerLevel server, int radius, int maxBlocks) {
        if (!ModConfig.FRANCISCO_BOSS.griefing.get() || !canGrief()) return;
        BlockPos origin = blockPosition();
        int broken = 0;

        for (int dx = -radius; dx <= radius && broken < maxBlocks; dx++)
            for (int dz = -radius; dz <= radius && broken < maxBlocks; dz++)
                for (int dy = -1; dy <= 1 && broken < maxBlocks; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    BlockState state = server.getBlockState(pos);
                    if (state.isAir() || ModConfig.isBlockBlacklisted(state.getBlock())) continue;
                    if (state.getDestroySpeed(server, pos) >= 5.0f) continue;

                    server.destroyBlock(pos, true, this);
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            4, 0.2, 0.2, 0.2, 0.05);
                    broken++;
                }
    }

    public void enterFinalRage() {
        setBossState(BossState.FINAL_RAGE);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                0.32 * ModConfig.FRANCISCO.speedMultiplier.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(
                25.0 * ModConfig.FRANCISCO.damageMultiplier.get());

        Level level = level();
        if (level instanceof ServerLevel server) {
            // Massive soul eruption
            server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 3, getZ(), 60, 3, 3, 3, 0.05);
            server.sendParticles(ParticleTypes.FLASH, getX(), getY() + 2, getZ(), 10, 2, 1, 2, 0);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 80, 5, 3, 5, 0.08);
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1, getZ(), 50, 4, 2, 4, 0.05);
            playSound(SoundEvents.WITHER_SPAWN, 5.0f, 0.5f);
        }

        // Shorter cooldowns in final rage
        bossSlamCooldown = 80;
        bossShockwaveCooldown = 100;
        bossRoarCooldown = 300;
    }

    // === CORE SYSTEM ===

    public boolean damageCoreIfApplicable(DamageSource source, float amount) {
        if (!isBossForm() || !hasActiveCores()) return false;
        if (coreBreakStunTimer > 0) return false;

        // Directional core damage: the core facing the attacker takes damage
        Vec3 attackDir = getLookAngle();
        if (source.getEntity() != null) {
            attackDir = new Vec3(getX() - source.getEntity().getX(), 0, getZ() - source.getEntity().getZ()).normalize();
        }

        // Map attack direction to core index (4 cores: front, right, back, left)
        double angle = Math.atan2(attackDir.z, attackDir.x);
        int coreIndex = (int)((angle + Math.PI) / (Math.PI / 2)) % CORES_TOTAL;
        if (coreIndex < 0) coreIndex += CORES_TOTAL;

        // If the facing core is already broken, find the nearest active one
        for (int attempts = 0; attempts < CORES_TOTAL; attempts++) {
            if (coreHealth[coreIndex] > 0) break;
            coreIndex = (coreIndex + 1) % CORES_TOTAL;
        }

        if (coreHealth[coreIndex] <= 0) return false;

        coreHealth[coreIndex] -= (int) amount;
        if (coreHealth[coreIndex] < 0) coreHealth[coreIndex] = 0;

        if (coreHealth[coreIndex] <= 0) {
            breakCore(coreIndex);
        }

        return true;
    }

    private void breakCore(int index) {
        int active = getActiveCoreCount() - 1;
        entityData.set(ACTIVE_CORES, active);

        Level level = level();
        if (level instanceof ServerLevel server) {
            playSound(ModSounds.FRANCISCO_CORE_BREAK.get(), 5.0f, 0.7f + random.nextFloat() * 0.3f);
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 2, getZ(), 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 2, getZ(), 40, 2, 2, 2, 0.05);
            server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 20, 1.5, 1, 1.5, 0.02);
        }

        coreBreakStunTimer = 20; // 1 second stun
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);

        if (active <= 0) {
            getAttribute(Attributes.ARMOR).setBaseValue(ModConfig.FRANCISCO_BOSS.armorWithoutCores.get());
            if (getHealth() / getMaxHealth() < 0.25f) {
                enterFinalRage();
            }
        }

        // Advancement check for core break
        if (getTarget() instanceof ServerPlayer sp) {
            var adv = sp.server.getAdvancements().getAdvancement(
                    new ResourceLocation("the_dwellers:break_worldroot_core"));
            if (adv != null) {
                var progress = sp.getAdvancements().getOrStartProgress(adv);
                if (!progress.isDone()) {
                    for (String criterion : progress.getRemainingCriteria()) {
                        sp.getAdvancements().award(adv, criterion);
                    }
                }
            }
        }
    }

    // === AI STEP ===

    @Override
    public void aiStep() {
        super.aiStep();
        updateBossEvent();

        if (coreBreakStunTimer > 0) coreBreakStunTimer--;

        BossState state = getBossState();

        if (state == BossState.TRANSFORMING) {
            transformTimer++;
            setDeltaMovement(Vec3.ZERO);
            getNavigation().stop();

            Level level = level();
            if (level instanceof ServerLevel server && transformTimer % 10 == 0) {
                server.sendParticles(ParticleTypes.LARGE_SMOKE,
                        getX() + (random.nextDouble() - 0.5) * 5,
                        getY() + 1 + random.nextDouble() * 4,
                        getZ() + (random.nextDouble() - 0.5) * 5,
                        5, 0.3, 0.2, 0.3, 0.02);
                BlockPos ground = blockPosition().below();
                BlockState gs = level.getBlockState(ground);
                if (!gs.isAir()) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, gs),
                            getX() + (random.nextDouble() - 0.5) * 4,
                            getY() + 0.3,
                            getZ() + (random.nextDouble() - 0.5) * 4,
                            4, 0.3, 0.1, 0.3, 0.02);
                }
            }

            if (transformTimer >= TRANSFORM_DURATION) {
                finishTransform();
            }
            handleBossMusic();
            return;
        }

        if (state == BossState.DEAD) return;

        // Normal state cooldowns
        if (rageCooldown > 0) rageCooldown--;
        if (slamCooldown > 0) slamCooldown--;
        if (destructiveSlamAnimTicks > 0) destructiveSlamAnimTicks--;
        if (roarCooldown > 0) roarCooldown--;
        if (weaknessTicks > 0) weaknessTicks--;

        // Boss attack cooldowns
        if (bossSlamCooldown > 0) bossSlamCooldown--;
        if (bossRootCageCooldown > 0) bossRootCageCooldown--;
        if (bossShockwaveCooldown > 0) bossShockwaveCooldown--;
        if (bossDebrisCooldown > 0) bossDebrisCooldown--;
        if (bossRoarCooldown > 0) bossRoarCooldown--;
        if (bossAttackCooldown > 0) bossAttackCooldown--;
        if (bossAttackAnimationTimer > 0) {
            bossAttackAnimationTimer--;
            if (bossAttackAnimationTimer <= 0) {
                entityData.set(BOSS_ATTACK_ANIMATION, 0);
            }
        }

        // Normal mode behavior — more aggressive
        if (!isBossActive()) {
            if (getTarget() != null && slamCooldown == 0 && distanceTo(getTarget()) < 6 && random.nextInt(30) == 0) {
                doDestructiveSlam();
                slamCooldown = 80;
                weaknessTicks = 60;
            }

            if (isRaging && rageCooldown <= 0) isRaging = false;

            if (weaknessTicks > 0) {
                setDeltaMovement(getDeltaMovement().scale(0.6));
            }

            // Always chase fast
            if (getTarget() instanceof Player) {
                double dist = distanceTo(getTarget());
                getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                        (dist < 8 ? 0.38 : 0.35) * ModConfig.FRANCISCO.speedMultiplier.get());

                if (dist < 15 && tickCount % 40 == 0 && random.nextInt(3) == 0) {
                    playSound(ModSounds.FRANCISCO_BREATH.get(), 3.0f, 0.6f + random.nextFloat() * 0.3f);
                }

                // Forest chase: break foliage as he pursues
                if (level().getBiome(blockPosition()).is(BiomeTags.IS_FOREST) && tickCount % 10 == 0) {
                    doForestChaseDestruction();
                }
            } else {
                getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                        0.28 * ModConfig.FRANCISCO.speedMultiplier.get());
            }

            if (onGround() && walkDist > stepCounter + 3) {
                stepCounter = (int) walkDist;
                spawnStepEffects();
                doStepKnockback();
                doEnvironmentDamage();
            }

            if (getTarget() instanceof Player player && tickCount % 15 == 0) {
                doProximityParticles(player);
                checkNarrowSpace(player);
            }

            // Try to transform to boss
            if (tickCount % 20 == 0 && getTarget() != null) {
                tryTransform();
            }
        } else {
            // Boss mode — recovery ticks
            if (bossRecoveryTicks > 0) bossRecoveryTicks--;

            // Boss mode step effects
            if (isBossForm() && onGround() && walkDist > stepCounter + 6) {
                stepCounter = (int) walkDist;
                if (level() instanceof ServerLevel server) {
                    BlockPos ground = blockPosition().below();
                    BlockState gs = level().getBlockState(ground);
                    if (!gs.isAir()) {
                        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, gs),
                                getX(), getY(), getZ(), 6, 1.0, 0, 1.0, 0.05);
                    }
                    server.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 4, 0.8, 0, 0.8, 0.03);
                }
                if (random.nextInt(3) == 0) playSound(ModSounds.FRANCISCO_STEP.get(), 4.0f, 0.5f + random.nextFloat() * 0.2f);
            }

            // Anti-cheese checks
            if (getTarget() instanceof Player player && tickCount % 10 == 0) {
                checkArenaBounds();
                checkPillarCheese(player);
                checkHidingCheese(player);
            }

            handleBossMusic();
        }
    }

    // === NORMAL MODE ATTACKS (unchanged) ===

    private void doDestructiveSlam() {
        destructiveSlamAnimTicks = 40;
        Level level = level();
        Vec3 lookVec = getLookAngle().normalize();
        AABB area = getBoundingBox().inflate(4, 2, 4);

        for (Entity e : level.getEntities(this, area)) {
            if (e instanceof LivingEntity living && e != this) {
                Vec3 dir = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ()).normalize();
                living.knockback(3.0, dir.x, dir.z);
                living.hurt(damageSources().mobAttack(this), 12);
            }
        }

        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 5, 1, 0.5, 1, 0);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), 30, 2, 0.5, 2, 0);
        }

        breakBlocksInCone(lookVec, 3.0, 60.0);
        playSound(ModSounds.FRANCISCO_ROAR.get(), 5.0f, 0.8f);
    }

    private void breakBlocksInCone(Vec3 direction, double radius, double angleDeg) {
        if (!ModConfig.ALLOW_GRIEFING.get() || !canGrief()) return;
        Level level = level();
        BlockPos origin = blockPosition();
        double angleRad = Math.toRadians(angleDeg);
        double cosAngle = Math.cos(angleRad);
        int broken = 0;
        int maxBreak = 6;

        for (int dx = -(int)radius; dx <= radius && broken < maxBreak; dx++)
            for (int dz = -(int)radius; dz <= radius && broken < maxBreak; dz++)
                for (int dy = -(int)radius; dy <= radius && broken < maxBreak; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    Vec3 toPos = new Vec3(pos.getX() - origin.getX(), 0, pos.getZ() - origin.getZ()).normalize();
                    if (direction.dot(toPos) < cosAngle) continue;
                    if (pos.distSqr(origin) > radius * radius) continue;

                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || ModConfig.isBlockBlacklisted(state.getBlock())) continue;
                    if (state.getDestroySpeed(level, pos) >= 4.0f && !isRaging) continue;

                    level.destroyBlock(pos, true, this);
                    if (level instanceof ServerLevel server) {
                        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                4, 0.2, 0.2, 0.2, 0.05);
                    }
                    broken++;
                }
    }

    private void doStepKnockback() {
        if (getTarget() == null) return;
        double range = isBossForm() ? 5.0 : 3.5;
        double force = isBossForm() ? 0.8 : 0.5;
        AABB stepArea = getBoundingBox().inflate(range, 1.0, range);
        for (Entity e : level().getEntities(this, stepArea)) {
            if (e instanceof Player player && e.isAlive()) {
                Vec3 dir = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ()).normalize();
                player.push(dir.x * force, 0.3, dir.z * force);
                player.hurtMarked = true;
                if (!(level() instanceof ServerLevel server)) continue;
                server.sendParticles(ParticleTypes.LARGE_SMOKE,
                    player.getX(), player.getY() + 0.5, player.getZ(),
                    4, 0.2, 0.1, 0.2, 0);
            }
        }
    }

    private void doEnvironmentDamage() {
        Level level = level();
        if (level.isClientSide || !canGrief()) return;
        BlockPos center = blockPosition();
        int radius = 2;

        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) continue;

                if (state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) ||
                        state.is(Blocks.GRASS) || state.is(Blocks.TALL_GRASS) ||
                        state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) ||
                        state.is(Blocks.DEAD_BUSH) || state.is(Blocks.VINE) ||
                        state.is(Blocks.GLOW_LICHEN) || state.is(Blocks.HANGING_ROOTS) ||
                        state.is(Blocks.MOSS_CARPET)) {
                    if (random.nextInt(3) == 0) level.destroyBlock(pos, true, this);
                }
            }
    }

    private void doForestChaseDestruction() {
        if (!ModConfig.ALLOW_GRIEFING.get() || !canGrief()) return;
        Level level = level();
        BlockPos center = blockPosition();
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos pos = center.offset(dx, 0, dz);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) continue;
                if (state.is(BlockTags.LEAVES) || state.is(Blocks.VINE) ||
                    state.is(Blocks.HANGING_ROOTS) || state.is(Blocks.MOSS_CARPET) ||
                    state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)) {
                    if (random.nextInt(4) == 0) {
                        level.destroyBlock(pos, true, this);
                        if (level instanceof ServerLevel server) {
                            server.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                5, 0.3, 0.1, 0.3, 0.02);
                        }
                    }
                }
            }
    }

    private void doProximityParticles(Player player) {
        if (!(level() instanceof ServerLevel server)) return;
        double dist = distanceTo(player);
        boolean inForest = level().getBiome(blockPosition()).is(BiomeTags.IS_FOREST);

        if (dist < 25 && random.nextInt(3) == 0) {
            server.sendParticles(ParticleTypes.END_ROD,
                    player.getX() + (random.nextDouble() - 0.5) * 12,
                    player.getY() + 3 + random.nextDouble() * 2,
                    player.getZ() + (random.nextDouble() - 0.5) * 12,
                    10, 0.3, 0.1, 0.3, 0.03);
        }
        if (dist < 15 && random.nextInt(2) == 0) {
            BlockPos ground = player.blockPosition().below();
            BlockState groundState = level().getBlockState(ground);
            if (!groundState.isAir()) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState),
                        player.getX() + (random.nextDouble() - 0.5) * 5,
                        player.getY() + 0.1,
                        player.getZ() + (random.nextDouble() - 0.5) * 5,
                        4, 0.3, 0, 0.3, 0.02);
            }
        }

        if (dist < 20 && inForest && random.nextInt(4) == 0) {
            server.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                    getX() + (random.nextDouble() - 0.5) * 6,
                    getY() + 4 + random.nextDouble() * 3,
                    getZ() + (random.nextDouble() - 0.5) * 6,
                    6, 0.5, 0.1, 0.5, 0.02);
        }

    }

    private void checkNarrowSpace(Player player) {
        if (!level().isClientSide) {
            boolean narrow = isPlayerInNarrowSpace(player);
            if (narrow) {
                narrowSpaceTimer++;
                if (narrowSpaceTimer > 60) {
                    getNavigation().moveTo(player, 0.6);
                    entranceBreakTimer = 0;
                    if (narrowSpaceTimer > 120) {
                        setTarget(null);
                        narrowSpaceTimer = 120;
                    }
                }
            } else {
                if (narrowSpaceTimer > 60 && getTarget() == null) tryBreakEntrance(player);
                narrowSpaceTimer = Math.max(0, narrowSpaceTimer - 1);
            }
        }
    }

    private boolean isPlayerInNarrowSpace(Player player) {
        BlockPos pos = player.blockPosition();
        int walls = 0;
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos check = pos.offset(dx, 0, dz);
                if (level().getBlockState(check).isSolid()) walls++;
                BlockPos above = pos.offset(dx, 1, dz);
                if (level().getBlockState(above).isSolid()) walls++;
            }
        return walls >= 8 || (walls >= 4 && level().getBlockState(pos.above(2)).isSolid());
    }

    private void tryBreakEntrance(Player player) {
        if (!ModConfig.ALLOW_GRIEFING.get() || !canGrief()) return;
        entranceBreakTimer++;
        if (entranceBreakTimer < 20) return;
        entranceBreakTimer = 0;

        BlockPos targetPos = player.blockPosition();
        Vec3 dir = new Vec3(targetPos.getX() - getX(), 0, targetPos.getZ() - getZ()).normalize();
        BlockPos checkPos = blockPosition().offset((int)Math.round(dir.x * 2), 0, (int)Math.round(dir.z * 2));

        for (int y = -1; y <= 2; y++) {
            BlockPos pos = checkPos.offset(0, y, 0);
            BlockState state = level().getBlockState(pos);
            if (state.isAir() || ModConfig.isBlockBlacklisted(state.getBlock())) continue;
            level().destroyBlock(pos, true, this);
            break;
        }
    }

    private void spawnStepEffects() {
        Level level = level();
        if (level instanceof ServerLevel server) {
            BlockPos groundPos = blockPosition().below();
            BlockState ground = level.getBlockState(groundPos);
            if (!ground.isAir()) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                        getX(), getY(), getZ(), 8, 0.8, 0, 0.8, 0.05);
            }
            server.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 5, 0.6, 0, 0.6, 0.03);
            if (random.nextInt(3) == 0) {
                for (int i = 0; i < 3; i++) {
                    server.sendParticles(ParticleTypes.END_ROD,
                            getX() + (random.nextDouble() - 0.5) * 3,
                            getY() + 4 + random.nextDouble() * 2,
                            getZ() + (random.nextDouble() - 0.5) * 3,
                            4, 0.2, 0.1, 0.2, 0.01);
                }
            }
        }
        playSound(ModSounds.FRANCISCO_STEP.get(), 3.0f, 0.7f + random.nextFloat() * 0.3f);
    }

    // === BOSS MUSIC ===

    private void handleBossMusic() {
        if (level().isClientSide) return;
        // The accessibility setting must silence an already-playing track too,
        // not only prevent new music from starting.
        if (!ModConfig.FRANCISCO_BOSS.musicEnabled.get() || ModConfig.ACCESSIBILITY.reducedBossMusic.get()) {
            if (musicStarted && getTarget() instanceof ServerPlayer sp) {
                sp.connection.send(new ClientboundStopSoundPacket(
                        ModSounds.FRANCISCO_BOSS_LOOP.get().getLocation(), getSoundSource()));
                sp.connection.send(new ClientboundStopSoundPacket(
                        ModSounds.FRANCISCO_BOSS_FINAL.get().getLocation(), getSoundSource()));
                musicStarted = false;
                lastMusicState = BossState.NORMAL;
            }
            return;
        }
        if (!(getTarget() instanceof ServerPlayer)) return;

        BossState state = getBossState();
        ServerPlayer player = (ServerPlayer) getTarget();
        double dist = distanceTo(player);

        if (dist > 80) {
            if (musicStarted) {
                player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_LOOP.get().getLocation(), getSoundSource()));
                player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_FINAL.get().getLocation(), getSoundSource()));
                musicStarted = false;
                lastMusicState = BossState.NORMAL;
            }
            return;
        }

        // Only play music when state changes, not on a timer
        if (state != lastMusicState) {
            // Stop previous music
            player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_LOOP.get().getLocation(), getSoundSource()));
            player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_FINAL.get().getLocation(), getSoundSource()));
            player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_INTRO.get().getLocation(), getSoundSource()));

            if (state == BossState.TRANSFORMING) {
                player.playNotifySound(ModSounds.FRANCISCO_BOSS_INTRO.get(), getSoundSource(), 3.0f, 1.0f);
            } else if (state == BossState.BOSS) {
                player.playNotifySound(ModSounds.FRANCISCO_BOSS_LOOP.get(), getSoundSource(), 3.0f, 1.0f);
            } else if (state == BossState.FINAL_RAGE) {
                player.playNotifySound(ModSounds.FRANCISCO_BOSS_FINAL.get(), getSoundSource(), 3.0f, 1.0f);
            }

            musicStarted = true;
            lastMusicState = state;
        }
    }

    private void updateBossEvent() {
        BossState state = getBossState();
        boolean visible = state == BossState.TRANSFORMING || state == BossState.BOSS || state == BossState.FINAL_RAGE;
        bossEvent.setVisible(visible);

        if (!visible) {
            bossEvent.removeAllPlayers();
            return;
        }

        if (!ModConfig.ACCESSIBILITY.reducedBossFog.get()) {
            bossEvent.setDarkenScreen(true);
            bossEvent.setCreateWorldFog(true);
        }
        bossEvent.setName(state == BossState.FINAL_RAGE
                ? Component.translatable("boss.the_dwellers.worldroot_colossus_final")
                : Component.translatable("boss.the_dwellers.worldroot_colossus"));
        bossEvent.setColor(state == BossState.FINAL_RAGE ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
        bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
    }

    // === HURT / DEATH ===

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Ranged attacks are less effective but not useless
        if (source.getDirectEntity() instanceof AbstractArrow) {
            amount *= 0.4f;
        }

        // Core damage: 35% damage while cores active
        if (isBossForm() && hasActiveCores()) {
            if (damageCoreIfApplicable(source, amount)) {
                amount *= 0.35f;
            }
        }

        // Invulnerable during transformation
        if (isTransforming()) {
            amount *= 0.0f;
        }

        // Player attacks enrage the boss briefly
        if (source.getEntity() instanceof Player) {
            isRaging = true;
            rageCooldown = 120;
        }

        return super.hurt(source, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt) {
            isRaging = true;
            rageCooldown = 100;
            target.push(getX() - target.getX(), 0.5, getZ() - target.getZ());

            if (target instanceof Player player) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
            }
        }
        return hurt;
    }

    @Override
    public void push(Entity entity) {
        if (entity instanceof Player player && getTarget() == player) {
            player.push(player.getX() - getX(), 0.4, player.getZ() - getZ());
            player.hurtMarked = true;
        }
        super.push(entity);
    }

    @Override
    protected float getSoundVolume() { return isBossForm() ? 6.0f : 5.0f; }

    @Override
    public int getMaxFallDistance() { return isBossForm() ? 40 : 20; }

    private LivingEntity lastTarget;

    @Override
    public void setTarget(LivingEntity target) {
        if (!isBossActive() && target == null && lastTarget instanceof Player player && player.isAlive() && !level().isClientSide) {
            if (player instanceof ServerPlayer sp) {
                var adv = sp.server.getAdvancements().getAdvancement(
                        new net.minecraft.resources.ResourceLocation("the_dwellers:survive_francisco"));
                if (adv != null) {
                    var progress = sp.getAdvancements().getOrStartProgress(adv);
                    if (!progress.isDone()) {
                        for (String criterion : progress.getRemainingCriteria()) {
                            sp.getAdvancements().award(adv, criterion);
                        }
                    }
                }
            }
        }
        lastTarget = target;
        super.setTarget(target);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        awardMilestone(player, "encounter_francisco");
        if (isBossActive() && getBossState() != BossState.DEAD) {
            bossEvent.addPlayer(player);
            awardMilestone(player, "witness_francisco_boss");
        }
    }

    /**
     * Grants every remaining criterion of a story advancement. These milestones
     * use the vanilla "impossible" trigger because they are awarded from code
     * rather than by a world event.
     */
    private static void awardMilestone(ServerPlayer player, String advancementName) {
        var advancement = player.server.getAdvancements().getAdvancement(
                new ResourceLocation("the_dwellers", advancementName));
        if (advancement == null) return;
        var progress = player.getAdvancements().getOrStartProgress(advancement);
        if (progress.isDone()) return;
        for (String criterion : progress.getRemainingCriteria()) {
            player.getAdvancements().award(advancement, criterion);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (isBossForm()) {
            if (random.nextInt(30) == 0 && bossRoarCooldown <= 0 && getTarget() != null) {
                return ModSounds.FRANCISCO_BOSS_ROAR.get();
            }
            if (random.nextInt(15) == 0) return ModSounds.FRANCISCO_IDLE_GROAN.get();
        } else {
            if (random.nextInt(20) == 0 && roarCooldown <= 0 && getTarget() != null) {
                roarCooldown = 200;
                extinguishNearbyTorches();
                doRoarEffects();
                return ModSounds.FRANCISCO_ROAR.get();
            }
        }
        return isBossForm() ? ModSounds.FRANCISCO_BREATH.get() : ModSounds.FRANCISCO_AMBIENT.get();
    }

    private void doRoarEffects() {
        if (!(level() instanceof ServerLevel server)) return;
        for (ServerPlayer player : server.players()) {
            if (player.distanceTo(this) < 20) {
                int duration = (int)(60 * (1.0 - player.distanceTo(this) / 20.0));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Math.max(20, duration), 2, false, false));
                server.sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY() + 1, player.getZ(), 3, 0.3, 0.3, 0.3, 0);
            }
        }
        server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 3, getZ(), 15, 1.5, 1, 1.5, 0.05);
    }

    private void extinguishNearbyTorches() {
        if (!canGrief()) return;
        Level level = level();
        BlockPos center = blockPosition();
        for (int x = -10; x <= 10; x++)
            for (int y = -4; y <= 4; y++)
                for (int z = -10; z <= 10; z++) {
                    BlockPos p = center.offset(x, y, z);
                    BlockState state = level.getBlockState(p);
                    if (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) ||
                            state.is(Blocks.SOUL_TORCH) || state.is(Blocks.SOUL_WALL_TORCH) ||
                            state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE) ||
                            state.is(Blocks.CANDLE) || state.is(Blocks.WHITE_CANDLE) ||
                            state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN)) {
                        level.destroyBlock(p, false);
                    }
                }
    }

    // === ANTI-CHEESE HELPERS ===

    private void checkArenaBounds() {
        if (!isBossForm()) return;
        if (arenaOrigin == null) arenaOrigin = blockPosition();
        if (!(getTarget() instanceof ServerPlayer player)) return;
        if (!(level() instanceof ServerLevel server)) return;

        double dist = distanceTo(player);
        double resetDist = ModConfig.FRANCISCO_BOSS.bossResetDistance.get();

        if (dist > resetDist) {
            resetWarningTimer++;
            if (resetWarningTimer > 100) {
                // Player too far: stop music, stop pursuing
                player.connection.send(new ClientboundStopSoundPacket(
                        ModSounds.FRANCISCO_BOSS_LOOP.get().getLocation(), getSoundSource()));
                musicStarted = false;
                setTarget(null);
                resetWarningTimer = 0;
                // Boss slowly heals over time after reset
                heal(1);
            } else if (resetWarningTimer > 40) {
                // Warning: stop pursuing
                getNavigation().stop();
            }
        } else {
            resetWarningTimer = 0;
        }
    }

    private void checkPillarCheese(Player player) {
        double heightAbove = player.getY() - getY();
        if (heightAbove > 6) {
            pillarTimer++;
            if (pillarTimer > 40 && bossDebrisCooldown <= 0 && canBossAttack()) {
                doBossFallingDebris();
                pillarTimer = 0;
            }
        } else {
            pillarTimer = Math.max(0, pillarTimer - 2);
        }
    }

    private void checkHidingCheese(Player player) {
        if (!hasLineOfSight(player) && distanceTo(player) < 30) {
            hideTimer++;
            if (hideTimer > 80 && canBossAttack()) {
                if (distanceTo(player) < 12 && bossShockwaveCooldown <= 0) {
                    doBossShockwave();
                } else if (bossRoarCooldown <= 0) {
                    doBossRoar();
                }
                hideTimer = 0;
            }
        } else {
            hideTimer = Math.max(0, hideTimer - 3);
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        if (isBossForm()) {
            if (getBossState() == BossState.FINAL_RAGE) return ModSounds.FRANCISCO_BOSS_ROAR.get();
            return ModSounds.FRANCISCO_HURT.get();
        }
        isRaging = true;
        rageCooldown = 120;
        return ModSounds.FRANCISCO_HURT.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        if (isBossForm()) {
            if (level() instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 4, getZ(), 3, 0, 0, 0, 0);
                server.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 2, getZ(), 80, 4, 4, 4, 0.05);
                server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 2, getZ(), 50, 3, 2, 3, 0.03);

                // Capture the killer before clearing the target: getDeathSound()
                // is where we stop navigation, but the advancement needs the
                // player who actually landed the finishing blow.
                var victim = getTarget();

                // Clear target and stop navigation
                setTarget(null);
                getNavigation().stop();
                setBossState(BossState.DEAD);

                // Award defeat advancement to tracking player
                if (victim instanceof ServerPlayer sp) {
                    var adv = sp.server.getAdvancements().getAdvancement(
                            new ResourceLocation("the_dwellers:defeat_worldroot_colossus"));
                    if (adv != null) {
                        var progress = sp.getAdvancements().getOrStartProgress(adv);
                        if (!progress.isDone()) {
                            for (String criterion : progress.getRemainingCriteria()) {
                                sp.getAdvancements().award(adv, criterion);
                            }
                        }
                    }
                }
            }
            return ModSounds.FRANCISCO_BOSS_DEATH.get();
        }
        return ModSounds.FRANCISCO_DEATH.get();
    }

    @Override
    public void die(DamageSource source) {
        Level level = level();
        if (level instanceof ServerLevel server) {
            bossEvent.removeAllPlayers();
            // Drop loot: Francisco Root Heart (boss form) or rare drop (normal)
            if (isBossForm() && random.nextFloat() < 0.75f) {
                spawnAtLocation(ModItems.FRANCISCO_ROOT_HEART.get());
            } else if (!isBossActive() && random.nextFloat() < 0.2f) {
                spawnAtLocation(ModItems.FRANCISCO_ROOT_HEART.get());
            }

            // Stop boss music for all nearby players
            for (ServerPlayer player : server.players()) {
                if (player.distanceTo(this) < 80) {
                    player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_LOOP.get().getLocation(), getSoundSource()));
                    player.connection.send(new ClientboundStopSoundPacket(ModSounds.FRANCISCO_BOSS_FINAL.get().getLocation(), getSoundSource()));
                    player.playNotifySound(ModSounds.FRANCISCO_BOSS_END.get(), getSoundSource(), 3.0f, 1.0f);
                }
            }

            // Award survive advancement to all players who were damaged by the boss
            if (isBossForm()) {
                for (ServerPlayer sp : server.players()) {
                    if (sp.distanceTo(this) < 60) {
                        var adv = sp.server.getAdvancements().getAdvancement(
                                new ResourceLocation("the_dwellers:survive_worldroot_colossus"));
                        if (adv != null) {
                            var progress = sp.getAdvancements().getOrStartProgress(adv);
                            if (!progress.isDone()) {
                                for (String criterion : progress.getRemainingCriteria()) {
                                    sp.getAdvancements().award(adv, criterion);
                                }
                            }
                        }
                    }
                }
            }
        }

        super.die(source);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossState", getBossState().id);
        tag.putInt("TransformTimer", transformTimer);
        tag.putIntArray("CoreHealth", coreHealth);
        tag.putInt("ActiveCores", getActiveCoreCount());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossState")) {
            BossState loaded = BossState.fromId(tag.getInt("BossState"));
            setBossState(loaded);
            transformTimer = tag.getInt("TransformTimer");
        }
        if (tag.contains("CoreHealth")) {
            int[] loaded = tag.getIntArray("CoreHealth");
            if (loaded.length == CORES_TOTAL) coreHealth = loaded;
        }
        if (tag.contains("ActiveCores")) {
            entityData.set(ACTIVE_CORES, tag.getInt("ActiveCores"));
        }
    }

    public static boolean checkFranciscSpawnRules(EntityType<? extends Monster> type, LevelAccessor level,
                                                    MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.COMMAND || reason == MobSpawnType.SPAWN_EGG)
            return true;
        if (ModConfig.DIRECTOR.enabled.get() && reason == MobSpawnType.NATURAL) return false;
        if (!ModConfig.FRANCISCO.enabled.get()) return false;
        if (level instanceof ServerLevel sl && sl.getMoonPhase() != 0) return false;
        return level.getBrightness(LightLayer.BLOCK, pos) < 7 && level.getBlockState(pos.below()).isSolid();
    }

    // === ANIMATION CONTROLLER ===

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 10, state -> {
            BossState bossState = getBossState();

            if (bossState == BossState.DEAD) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.francisco_dweller_boss.boss_death", Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }

            if (bossState == BossState.TRANSFORMING) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.francisco_dweller_boss.boss_transform", Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }

            String bossAttackAnim = getBossAttackAnimationName();
            if (bossAttackAnim != null) {
                state.getController().setAnimation(RawAnimation.begin().then(bossAttackAnim, Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }

            if (bossState == BossState.FINAL_RAGE) {
                if (state.isMoving()) {
                    state.getController().setAnimation(
                            RawAnimation.begin().then("animation.francisco_dweller_boss.boss_walk", Animation.LoopType.LOOP));
                } else {
                    state.getController().setAnimation(
                            RawAnimation.begin().then("animation.francisco_dweller_boss.boss_final_rage", Animation.LoopType.LOOP));
                }
                return PlayState.CONTINUE;
            }

            if (bossState == BossState.BOSS) {
                if (state.isMoving()) {
                    state.getController().setAnimation(
                            RawAnimation.begin().then("animation.francisco_dweller_boss.boss_walk", Animation.LoopType.LOOP));
                } else {
                    state.getController().setAnimation(
                            RawAnimation.begin().then(getTarget() != null ? "animation.francisco_dweller_boss.boss_combat_idle" : "animation.francisco_dweller_boss.boss_idle", Animation.LoopType.LOOP));
                }
                return PlayState.CONTINUE;
            }

            // Normal mode animations
            if (destructiveSlamAnimTicks > 0) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.francisco_dweller.destructive_slam", Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }
            if (this.swinging) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.francisco_dweller.attack", Animation.LoopType.PLAY_ONCE));
                return PlayState.CONTINUE;
            }
            if (isRaging) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.francisco_dweller.rage", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (state.isMoving()) {
                String anim = getTarget() != null ? "animation.francisco_dweller.run" : "animation.francisco_dweller.walk";
                state.getController().setAnimation(RawAnimation.begin().then(anim, Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            if (getTarget() != null) {
                state.getController().setAnimation(
                        RawAnimation.begin().then("animation.francisco_dweller.stalk", Animation.LoopType.LOOP));
                return PlayState.CONTINUE;
            }
            state.getController().setAnimation(
                    RawAnimation.begin().then("animation.francisco_dweller.idle", Animation.LoopType.LOOP));
            return PlayState.CONTINUE;
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public double getTick(Object o) { return tickCount; }
}
