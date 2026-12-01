package com.dwellers.mod.entity;

import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.registration.ModEntities;
import com.dwellers.mod.registration.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

@Mod.EventBusSubscriber(modid = "the_dwellers", bus = Mod.EventBusSubscriber.Bus.FORGE)
public class HorrorDirector {
    private static final Map<ServerLevel, HorrorDirector> INSTANCES = new HashMap<>();

    private final ServerLevel level;
    private final Map<UUID, PlayerSession> sessions = new HashMap<>();
    private final List<SpawnSignal> pendingSignals = new ArrayList<>();
    private final Random random = new Random();

    private int globalCooldown = 0;
    private int tickCounter = 0;

    private static final int SALT_WARD_TICKS = 20 * 60;
    private static final int ROOT_DELAY_TICKS = 20 * 90;
    private static final int ENZO_AMBUSH_WARD_TICKS = 20 * 120;

    private HorrorDirector(ServerLevel level) {
        this.level = level;
    }

    public static HorrorDirector get(ServerLevel level) {
        return INSTANCES.computeIfAbsent(level, HorrorDirector::new);
    }

    /**
     * Drop the director when its dimension unloads. A WeakHashMap would not fix
     * this: the value holds a strong reference back to its ServerLevel key, so
     * the entry would never be collectable. Explicit removal is required.
     */
    @SubscribeEvent
    public static void onWorldUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel server)) return;
        HorrorDirector director = INSTANCES.remove(server);
        if (director != null) {
            director.sessions.clear();
            director.pendingSignals.clear();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        INSTANCES.values().removeIf(director -> director.level.getServer() == event.getServer());
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel server)) return;
        if (!ModConfig.DIRECTOR.enabled.get()) return;
        get(server).tick();
    }

    private void tick() {
        tickCounter++;
        if (globalCooldown > 0) globalCooldown--;

        updatePlayerSessions();
        processSpawnSignals();

        // Dynamic atmospheric events (every 40 ticks)
        if (tickCounter % 40 == 0) {
            for (PlayerSession session : sessions.values()) {
                if (session.encounterCount > 0 && random.nextFloat() < session.getEventChance() * 0.5f) {
                    triggerDynamicEvent(session);
                    break; // One event per tick
                }
            }
        }

        if (globalCooldown > 0) return;
        if (tickCounter % 20 != 0) return;
        if (!isDimensionAllowed()) return;

        for (PlayerSession session : sessions.values()) {
            if (!session.canTriggerEvent()) continue;
            if (random.nextFloat() > session.getEventChance()) continue;
            if (!isBiomeAllowed(session.player.blockPosition())) continue;

            int activeDwellers = countActiveDwellers(session.player);
            if (activeDwellers >= ModConfig.DIRECTOR.maxSimultaneousDwellers.get()) continue;

            // First/mid stage: sometimes trigger dynamic event instead of spawn
            if (session.getEncounterStage() != EncounterStage.LATE_STAGE && random.nextFloat() < 0.3f) {
                triggerDynamicEvent(session);
                globalCooldown = getAdjustedCooldown() / 2;
                session.lastEventTime = tickCounter;
                break;
            }

            DwellerChoice choice = selectDweller(session);
            if (choice == null) continue;

            if (choice.type == DwellerType.ENZO && session.consumeEnzoAmbushWard()) {
                triggerDynamicEvent(session, DynamicEventType.ENZO_TELL);
                session.player.displayClientMessage(
                        Component.translatable("item.the_dwellers.claw_talisman.block").withStyle(ChatFormatting.DARK_PURPLE),
                        true);
                globalCooldown = Math.max(100, getAdjustedCooldown() / 3);
                session.lastEventTime = tickCounter;
                break;
            }

            BlockPos spawnPos = findSpawnPosition(session.player, choice.type);
            if (spawnPos == null) continue;

            beginSpawnSequence(choice.type, session.player, spawnPos);
            globalCooldown = getAdjustedCooldown();
            session.lastEventTime = tickCounter;
            break;
        }
    }

    private void triggerDynamicEvent(PlayerSession session) {
        triggerDynamicEvent(session, selectDynamicEvent(session));
    }

    private DynamicEventType selectDynamicEvent(PlayerSession session) {
        if (session.lastDynamicEvent != null
                && tickCounter - session.lastDynamicEventTick < 500
                && session.dynamicChainDepth < 2
                && random.nextFloat() < 0.6f) {
            return switch (session.lastDynamicEvent) {
                case WHISPER -> DynamicEventType.FOOTSTEPS_CIRCLING;
                case FOOTSTEPS_CIRCLING -> selectMostLikelyTell(session);
                case DOOR_KNOCK -> DynamicEventType.WHISPER;
                case TORCH_FLICKER -> DynamicEventType.KAUAN_TELL;
                case FAKE_CAVE_IN -> DynamicEventType.ENZO_TELL;
                case DISTANT_ROAR -> DynamicEventType.FRANCISCO_TELL;
                case HEARTBEAT -> DynamicEventType.SHADOW_GLIMPSE;
                default -> randomBaseDynamicEvent(session);
            };
        }

        if (session.getDreadPressure() > 0.55f && random.nextFloat() < 0.35f) {
            return random.nextBoolean() ? DynamicEventType.HEARTBEAT : selectMostLikelyTell(session);
        }

        return randomBaseDynamicEvent(session);
    }

    private DynamicEventType randomBaseDynamicEvent(PlayerSession session) {
        BlockPos pos = session.player.blockPosition();
        boolean inCave = !level.canSeeSky(pos) && pos.getY() < 40;

        if (inCave && random.nextFloat() < 0.35f) {
            return random.nextBoolean() ? DynamicEventType.FAKE_CAVE_IN : DynamicEventType.ENZO_TELL;
        }
        if (session.darknessFear > session.isolationFear && random.nextFloat() < 0.25f) {
            return DynamicEventType.TORCH_FLICKER;
        }
        if (session.isolationFear > 0.55f && random.nextFloat() < 0.25f) {
            return DynamicEventType.WHISPER;
        }

        return switch (random.nextInt(8)) {
            case 0 -> DynamicEventType.FAKE_CAVE_IN;
            case 1 -> DynamicEventType.TORCH_FLICKER;
            case 2 -> DynamicEventType.DOOR_KNOCK;
            case 3 -> DynamicEventType.FOOTSTEPS_CIRCLING;
            case 4 -> DynamicEventType.DISTANT_ROAR;
            case 5 -> DynamicEventType.FRANCISCO_TELL;
            case 6 -> DynamicEventType.KAUAN_TELL;
            default -> DynamicEventType.WHISPER;
        };
    }

    private DynamicEventType selectMostLikelyTell(PlayerSession session) {
        if (session.enzoEncounters >= session.franciscoEncounters && session.enzoEncounters >= session.kauanEncounters) {
            return DynamicEventType.ENZO_TELL;
        }
        if (session.franciscoEncounters >= session.kauanEncounters) {
            return DynamicEventType.FRANCISCO_TELL;
        }
        return DynamicEventType.KAUAN_TELL;
    }

    private void triggerDynamicEvent(PlayerSession session, DynamicEventType eventType) {
        ServerPlayer player = session.player;
        BlockPos pos = player.blockPosition();
        boolean inCave = !level.canSeeSky(pos) && pos.getY() < 40;

        // The director is server-only, so no side check or cast is needed.
        ServerLevel server = level;

        switch (eventType) {
            case FAKE_CAVE_IN -> {
                if (inCave) {
                    // Rock falling sounds and particles
                    level.playSound(null, pos.getX(), pos.getY() + 3, pos.getZ(),
                            SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, scaledVolume(0.3f), 0.5f);
                    for (int i = 0; i < 15; i++) {
                        server.sendParticles(ParticleTypes.POOF,
                                pos.getX() + (random.nextDouble() - 0.5) * 4,
                                pos.getY() + 2 + random.nextDouble() * 3,
                                pos.getZ() + (random.nextDouble() - 0.5) * 4,
                                3, 0.3, 0.2, 0.3, 0.02);
                    }
                }
            }
            case TORCH_FLICKER -> {
                // Nearby torches flicker and dim briefly (uses cached positions)
                for (BlockPos check : session.getLightSourcePositions()) {
                    server.sendParticles(ParticleTypes.SMOKE,
                            check.getX() + 0.5, check.getY() + 0.5, check.getZ() + 0.5,
                            4, 0.2, 0.1, 0.2, 0.02);
                }
                level.playSound(null, pos.getX(), pos.getY(), pos.getZ(),
                        SoundEvents.CANDLE_EXTINGUISH, SoundSource.HOSTILE, scaledVolume(0.2f), 1.5f);
            }
            case DOOR_KNOCK -> {
                // Knocking sound from a random direction
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 5 + random.nextDouble() * 8;
                Vec3 knockPos = new Vec3(
                        player.getX() + Math.cos(angle) * dist,
                        player.getY(),
                        player.getZ() + Math.sin(angle) * dist);
                level.playSound(null, knockPos.x, knockPos.y, knockPos.z,
                        SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.HOSTILE, scaledVolume(0.4f), 0.8f);
                level.playSound(null, knockPos.x, knockPos.y, knockPos.z,
                        SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.HOSTILE, scaledVolume(0.3f), 0.6f);
            }
            case FOOTSTEPS_CIRCLING -> {
                // Footsteps circling the player
                for (int step = 0; step < 6; step++) {
                    double angle = step * Math.PI / 3;
                    double dist = 8 + random.nextDouble() * 4;
                    Vec3 stepPos = new Vec3(
                            player.getX() + Math.cos(angle) * dist,
                            player.getY(),
                            player.getZ() + Math.sin(angle) * dist);
                    level.playSound(null, stepPos.x, stepPos.y, stepPos.z,
                            ModSounds.FRANCISCO_STEP.get(), SoundSource.HOSTILE, scaledVolume(0.15f), 0.7f);
                }
            }
            case DISTANT_ROAR -> {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, scaledVolume(0.2f), 0.4f);
                session.tension = Math.min(1, session.tension + 0.05f);
            }
            case WHISPER -> {
                level.playSound(null, player.getX(), player.getY() + 1, player.getZ(),
                        ModSounds.KAUAN_WHISPER.get(), SoundSource.HOSTILE, scaledVolume(0.15f), 0.8f);
            }
            case HEARTBEAT -> {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.HEARTBEAT_LOW.get(), SoundSource.HOSTILE, scaledVolume(0.35f), 0.8f);
                server.sendParticles(ParticleTypes.SCULK_SOUL,
                        player.getX(), player.getY() + 1, player.getZ(),
                        8, 0.35, 0.35, 0.35, 0.01);
                if (session.getDreadPressure() > 0.75f) {
                    if (!ModConfig.ACCESSIBILITY.reducedDarkness.get()) {
                        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 35, 0, false, false));
                    }
                }
            }
            case SHADOW_GLIMPSE -> {
                Vec3 look = player.getLookAngle();
                Vec3 behind = player.position().subtract(look.x * 4, 0, look.z * 4);
                level.playSound(null, behind.x, player.getY(), behind.z,
                        ModSounds.STATIC_PULSE.get(), SoundSource.HOSTILE, scaledVolume(0.25f), 0.7f);
                server.sendParticles(ParticleTypes.SMOKE,
                        behind.x, player.getY() + 1.2, behind.z,
                        12, 0.35, 0.6, 0.35, 0.015);
            }
            case FRANCISCO_TELL -> {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 10 + random.nextDouble() * 10;
                Vec3 tellPos = new Vec3(
                        player.getX() + Math.cos(angle) * dist,
                        player.getY(),
                        player.getZ() + Math.sin(angle) * dist);
                level.playSound(null, tellPos.x, tellPos.y, tellPos.z,
                        random.nextBoolean() ? ModSounds.DISTANT_BRANCH_SNAP.get() : ModSounds.FRANCISCO_TREE_BREAK.get(),
                        SoundSource.HOSTILE, scaledVolume(0.3f), 0.7f);
                BlockPos groundPos = BlockPos.containing(tellPos).below();
                BlockState ground = level.getBlockState(groundPos);
                if (!ground.isAir()) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                            tellPos.x, tellPos.y + 0.1, tellPos.z,
                            12, 0.6, 0.15, 0.6, 0.035);
                }
            }
            case KAUAN_TELL -> {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 5 + random.nextDouble() * 5;
                Vec3 tellPos = new Vec3(
                        player.getX() + Math.cos(angle) * dist,
                        player.getY() + 1,
                        player.getZ() + Math.sin(angle) * dist);
                level.playSound(null, tellPos.x, tellPos.y, tellPos.z,
                        random.nextBoolean() ? ModSounds.KAUAN_BREATH.get() : ModSounds.KAUAN_WHISPER_CLOSE.get(),
                        SoundSource.HOSTILE, scaledVolume(0.2f), 0.9f);
                server.sendParticles(ParticleTypes.REVERSE_PORTAL,
                        tellPos.x, tellPos.y, tellPos.z,
                        14, 0.25, 0.4, 0.25, 0.015);
            }
            case ENZO_TELL -> {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 4 + random.nextDouble() * 6;
                Vec3 tellPos = new Vec3(
                        player.getX() + Math.cos(angle) * dist,
                        player.getY() - 0.4,
                        player.getZ() + Math.sin(angle) * dist);
                level.playSound(null, tellPos.x, tellPos.y, tellPos.z,
                        random.nextBoolean() ? ModSounds.ENZO_WARNING_CLICK.get() : ModSounds.CAVE_AIR_SHIFT.get(),
                        SoundSource.HOSTILE, scaledVolume(0.35f), 1.1f);
                server.sendParticles(ParticleTypes.SCULK_SOUL,
                        tellPos.x, tellPos.y + 0.4, tellPos.z,
                        10, 0.3, 0.2, 0.3, 0.02);
            }
        }
        session.recordDynamicEvent(eventType, tickCounter);
    }

    public enum DynamicEventType {
        FAKE_CAVE_IN,
        TORCH_FLICKER,
        DOOR_KNOCK,
        FOOTSTEPS_CIRCLING,
        DISTANT_ROAR,
        WHISPER,
        HEARTBEAT,
        SHADOW_GLIMPSE,
        FRANCISCO_TELL,
        KAUAN_TELL,
        ENZO_TELL
    }

    private boolean isDimensionAllowed() {
        List<? extends String> allowed = ModConfig.DIRECTOR.allowedDimensions.get();
        if (allowed.isEmpty()) return true; // empty = all dimensions allowed
        String dimId = level.dimension().location().toString();
        return allowed.contains(dimId);
    }

    private boolean isBiomeAllowed(BlockPos pos) {
        var biome = level.getBiome(pos);

        // Check forbidden tags first
        for (String tagStr : ModConfig.DIRECTOR.forbiddenBiomeTags.get()) {
            try {
                var tagKey = net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.BIOME,
                        new ResourceLocation(tagStr));
                if (biome.is(tagKey)) return false;
            } catch (Exception ignored) {}
        }

        // If allowed tags list is non-empty, biome must match at least one
        List<? extends String> allowed = ModConfig.DIRECTOR.allowedBiomeTags.get();
        if (allowed.isEmpty()) return true; // empty = all biomes allowed

        for (String tagStr : allowed) {
            try {
                var tagKey = net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.BIOME,
                        new ResourceLocation(tagStr));
                if (biome.is(tagKey)) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private void updatePlayerSessions() {
        for (ServerPlayer player : level.players()) {
            // Don't allocate a session for dead players; they are pruned below.
            if (!player.isAlive()) continue;
            PlayerSession session = sessions.computeIfAbsent(
                    player.getUUID(), uuid -> new PlayerSession(player));

            // The cache timer counts ticks, so it must be ticked every tick to
            // actually refresh every 60 ticks (previously it was only called
            // every 10 ticks, giving a 600-tick refresh).
            session.updateCache();

            if (tickCounter % 10 != 0) continue;

            session.update();
            session.maybeEmitDreadEffect();
        }

        sessions.values().removeIf(s -> {
            Player p = level.getPlayerByUUID(s.player.getUUID());
            return p == null || !p.isAlive();
        });
    }

    private DwellerChoice selectDweller(PlayerSession session) {
        float tension = session.getTension();
        Difficulty diff = level.getDifficulty();

        BlockPos playerPos = session.player.blockPosition();
        var biome = level.getBiome(playerPos);

        boolean isForest = biome.is(Biomes.FOREST) || biome.is(Biomes.DARK_FOREST) ||
                biome.is(Biomes.TAIGA) || biome.is(Biomes.OLD_GROWTH_PINE_TAIGA) ||
                biome.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA);
        boolean isCave = !level.canSeeSky(playerPos) && playerPos.getY() < 40;
        boolean isOpen = !isForest && !isCave;

        float torchCount = session.getLightSources();
        boolean hasTorches = torchCount > 2;
        boolean hasLanterns = torchCount > 5;
        boolean hasCampfire = session.getCampfires() > 0;

        // Use config spawn weights as base, apply biome/environment modifiers
        int franciscoWeight = ModConfig.FRANCISCO.spawnWeight.get();
        int kauanWeight = ModConfig.KAUAN.spawnWeight.get();
        int enzoWeight = ModConfig.ENZO.spawnWeight.get();

        // Zero means "never spawn this dweller" - if all three are zero the
        // director must stay idle, as the config validation warning promises.
        if (franciscoWeight <= 0 && kauanWeight <= 0 && enzoWeight <= 0) return null;

        // Biome modifiers
        if (isForest) franciscoWeight = (int)(franciscoWeight * 2.5f);
        else franciscoWeight = (int)(franciscoWeight * 0.4f);

        if (isOpen) kauanWeight = (int)(kauanWeight * 2.3f);
        else kauanWeight = (int)(kauanWeight * 0.4f);

        if (isCave) enzoWeight = (int)(enzoWeight * 3.0f);
        else enzoWeight = (int)(enzoWeight * 0.3f);

        // Light source penalties
        if (hasCampfire) franciscoWeight = Math.max(1, franciscoWeight / 8);
        if (hasLanterns) kauanWeight = Math.max(1, kauanWeight / 2);
        if (hasTorches) enzoWeight = Math.max(1, enzoWeight / 8);

        // Encounter memory: adapt dweller choice to player behavior
        // Player uses torches often → Enzo avoids direct ambush, Francisco more likely
        if (session.torchUsageCount > 5) {
            franciscoWeight = (int)(franciscoWeight * 1.3f);
            enzoWeight = (int)(enzoWeight * 0.5f);
        }
        // Player hides indoors → Kauan opens doors/knocks more
        if (session.indoorHidingCount > 3) {
            kauanWeight = (int)(kauanWeight * 1.5f);
        }
        // Player runs from Francisco → Francisco uses more ranged attacks
        if (session.fleeFromFranciscoCount > 2) {
            franciscoWeight = (int)(franciscoWeight * 1.2f);
        }

        if (session.franciscoDelayTicks > 0) {
            franciscoWeight = Math.max(1, (int)(franciscoWeight * 0.35f));
        }

        if (session.flareAttention > 0 && isCave) {
            enzoWeight = (int)(enzoWeight * (1.0f + Math.min(0.75f, session.flareAttention)));
        }

        if (session.enzoAmbushWardTicks > 0) {
            enzoWeight = Math.max(1, (int)(enzoWeight * 0.45f));
        }

        // Multiplayer: target isolated players with Kauan, aggressive with Francisco
        if (!session.hasNearbyAllies()) {
            kauanWeight = (int)(kauanWeight * 1.4f);
        } else if (session.aggressiveHitsCount > 5) {
            franciscoWeight = (int)(franciscoWeight * 1.3f);
        }

        // Progressive stages affect selection
        EncounterStage stage = session.getEncounterStage();
        if (stage == EncounterStage.FIRST_SIGHTING) {
            // First encounters favor Kauan (stalker, less direct combat)
            kauanWeight = (int)(kauanWeight * 1.5f);
            franciscoWeight = (int)(franciscoWeight * 0.5f);
        } else if (stage == EncounterStage.LATE_STAGE) {
            // Late stage: Francisco more likely, coordinated pressure
            franciscoWeight = (int)(franciscoWeight * 1.4f);
        }

        boolean canSpawnFrancisco = ModConfig.FRANCISCO.enabled.get() && tension > 0.7f
                && level.dimension() == Level.OVERWORLD && level.getMoonPhase() == 0;
        boolean canSpawnKauan = ModConfig.KAUAN.enabled.get() && tension > 0.3f
                && level.dimension() == Level.OVERWORLD;
        boolean canSpawnEnzo = ModConfig.ENZO.enabled.get() && tension > 0.4f;

        List<DwellerChoice> candidates = new ArrayList<>();
        if (canSpawnFrancisco) candidates.add(new DwellerChoice(DwellerType.FRANCISCO, franciscoWeight));
        if (canSpawnKauan) candidates.add(new DwellerChoice(DwellerType.KAUAN, kauanWeight));
        if (canSpawnEnzo) candidates.add(new DwellerChoice(DwellerType.ENZO, enzoWeight));

        if (diff == Difficulty.EASY) candidates.removeIf(c -> c.type == DwellerType.FRANCISCO);
        if (diff == Difficulty.PEACEFUL) return null;

        // Environment modifiers can truncate a positive config weight to zero;
        // such a candidate must never win the weighted roll.
        candidates.removeIf(c -> c.weight <= 0);
        if (candidates.isEmpty()) return null;

        int totalWeight = candidates.stream().mapToInt(c -> c.weight).sum();
        int roll = random.nextInt(totalWeight);
        int cumulative = 0;
        for (DwellerChoice c : candidates) {
            cumulative += c.weight;
            if (roll < cumulative) return c;
        }
        // Unreachable for positive weights, but never spawn an excluded type.
        return null;
    }

    private BlockPos findSpawnPosition(ServerPlayer player, DwellerType type) {
        BlockPos center = player.blockPosition();
        double minDist = type == DwellerType.ENZO ? 5 : 8;
        double maxDist = type == DwellerType.ENZO ? 12 : 20;

        for (int i = 0; i < 20; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            int x = center.getX() + (int) (Math.cos(angle) * dist);
            int z = center.getZ() + (int) (Math.sin(angle) * dist);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);

            if (Math.abs(y - center.getY()) > 8) continue;

            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getBlockState(pos).isAir()) continue;
            if (!level.getBlockState(pos.below()).isSolid()) continue;

            ClipContext ctx = new ClipContext(
                    new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
                    new Vec3(center.getX() + 0.5, center.getY() + 1.5, center.getZ() + 0.5),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, null);
            boolean canSeePlayer = !level.clip(ctx).getType().equals(BlockHitResult.Type.BLOCK);

            if (type == DwellerType.ENZO && canSeePlayer) return pos;
            if (type == DwellerType.KAUAN && !canSeePlayer) return pos;
            if (type == DwellerType.FRANCISCO) return pos;
        }
        return null;
    }

    private int countActiveDwellers(ServerPlayer player) {
        // Count pending spawn signals
        int pending = (int) pendingSignals.stream()
                .filter(s -> s.player.getUUID().equals(player.getUUID()))
                .count();

        // Count already spawned dwellers targeting this player
        int spawned = 0;
        AABB area = player.getBoundingBox().inflate(64);
        spawned += level.getEntitiesOfClass(FranciscoDwellerEntity.class, area,
                e -> e.isAlive() && player.equals(e.getTarget())).size();
        spawned += level.getEntitiesOfClass(KauanDwellerEntity.class, area,
                e -> e.isAlive() && player.equals(e.getTarget())).size();
        spawned += level.getEntitiesOfClass(EnzoDwellerEntity.class, area,
                e -> e.isAlive() && player.equals(e.getTarget())).size();

        return pending + spawned;
    }

    private void beginSpawnSequence(DwellerType type, ServerPlayer player, BlockPos pos) {
        if (!ModConfig.DIRECTOR.enableSpawnSignals.get()) {
            SpawnSignal signal = new SpawnSignal(type, player, pos, 0, tickCounter);
            pendingSignals.add(signal);
            PlayerSession session = sessions.get(player.getUUID());
            if (session != null) session.recordEncounter(type);
            return;
        }
        int prepareTicks = switch (type) {
            case FRANCISCO -> 400 + random.nextInt(400);
            case KAUAN -> 60;
            case ENZO -> 40;
        };
        SpawnSignal signal = new SpawnSignal(type, player, pos, prepareTicks, tickCounter);
        pendingSignals.add(signal);

        // Record encounter for progressive stages
        PlayerSession session = sessions.get(player.getUUID());
        if (session != null) session.recordEncounter(type);
    }

    private void processSpawnSignals() {
        Iterator<SpawnSignal> it = pendingSignals.iterator();
        while (it.hasNext()) {
            SpawnSignal signal = it.next();
            signal.remainingTicks--;

            PlayerSession session = sessions.get(signal.player.getUUID());
            if (session != null && session.isSaltWardActive()) {
                emitWardBlock(signal);
                it.remove();
                continue;
            }

            if (signal.remainingTicks > 0) {
                emitSignalEffects(signal);
            } else {
                doActualSpawn(signal);
                it.remove();
            }
        }
        pendingSignals.removeIf(s -> {
            Player p = level.getPlayerByUUID(s.player.getUUID());
            return p == null || !p.isAlive() || p.distanceToSqr(s.pos.getX(), s.pos.getY(), s.pos.getZ()) > 1600;
        });
    }

    private void emitWardBlock(SpawnSignal signal) {
        level.playSound(null, signal.player.getX(), signal.player.getY(), signal.player.getZ(),
                ModSounds.DWELLER_PRESENCE_LOW.get(), SoundSource.HOSTILE, scaledVolume(0.25f), 1.5f);
        level.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                signal.player.getX(), signal.player.getY() + 0.1, signal.player.getZ(),
                24, 2.5, 0.05, 2.5, 0.02);
        signal.player.displayClientMessage(
                Component.translatable("item.the_dwellers.salt_ward.block", signal.type.name().toLowerCase())
                        .withStyle(ChatFormatting.WHITE), true);
    }

    private void emitSignalEffects(SpawnSignal signal) {
        float progress = 1.0f - (float) signal.remainingTicks / signal.totalTicks;
        int intensity = (int) (progress * 5) + 1;
        boolean isFrancisco = signal.type == DwellerType.FRANCISCO;
        boolean inForest = level.getBiome(signal.pos).is(Biomes.FOREST) || level.getBiome(signal.pos).is(Biomes.DARK_FOREST)
                || level.getBiome(signal.pos).is(Biomes.TAIGA) || level.getBiome(signal.pos).is(Biomes.BIRCH_FOREST);
        boolean inCave = signal.pos.getY() < 40 && !level.canSeeSky(signal.pos);

        if (signal.remainingTicks == signal.totalTicks - 1) {
            playSignalSound(signal, true);
            if (isFrancisco) {
                level.sendParticles(ParticleTypes.FLASH, signal.player.getX(), signal.player.getY() + 1, signal.player.getZ(),
                        1, 0, 0, 0, 0);
                level.playSound(null, signal.player.getX(), signal.player.getY(), signal.player.getZ(),
                        SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 0.3f, 1.5f);
            }
        }

        if (isFrancisco) {
            int footstepInterval = Math.max(15, 50 - (int)(progress * 35));
            if (signal.remainingTicks % footstepInterval == 0) {
                float volume = 0.2f + progress * 0.6f;
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = 20 + random.nextDouble() * 25 - progress * 15;
                Vec3 footstepPos = new Vec3(
                        signal.player.getX() + Math.cos(angle) * dist,
                        signal.player.getY(),
                        signal.player.getZ() + Math.sin(angle) * dist
                );
                level.playSound(null, footstepPos.x, footstepPos.y, footstepPos.z,
                        ModSounds.FRANCISCO_STEP.get(),
                        SoundSource.HOSTILE, volume, 0.5f + random.nextFloat() * 0.3f);

                level.sendParticles(ParticleTypes.POOF,
                        footstepPos.x, signal.player.getY(), footstepPos.z,
                        6, 0.5, 0, 0.5, 0.03);
                BlockPos groundPos = BlockPos.containing(footstepPos).below();
                BlockState ground = level.getBlockState(groundPos);
                if (!ground.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                            footstepPos.x, footstepPos.y, footstepPos.z,
                            6, 0.4, 0.1, 0.4, 0.03);
                }
                if (progress > 0.5f && random.nextInt(3) == 0) {
                    signal.player.indicateDamage(signal.player.getX() - footstepPos.x, signal.player.getZ() - footstepPos.z);
                }
            }
            if (progress > 0.4f && signal.remainingTicks % 30 == 0) {
                level.playSound(null, signal.player.getX(), signal.player.getY(), signal.player.getZ(),
                        SoundEvents.AMBIENT_CAVE.get(), SoundSource.HOSTILE, 0.4f, 0.3f);
            }
        } else {
            if (signal.remainingTicks % 8 == 0) {
                playSignalSound(signal, false);
            }
        }

        if (signal.remainingTicks % 3 == 0) {
            double cx = signal.pos.getX() + 0.5;
            double cy = signal.pos.getY();
            double cz = signal.pos.getZ() + 0.5;
            for (int i = 0; i < intensity + 2; i++) {
                double dx = cx + (random.nextDouble() - 0.5) * 4;
                double dz = cz + (random.nextDouble() - 0.5) * 4;
                double dy = cy + random.nextDouble() * 3;

                if (inForest && isFrancisco && progress > 0.2f) {
                    level.sendParticles(ParticleTypes.ITEM_SNOWBALL, dx, dy, dz, 3, 0.4, 0.1, 0.4, 0.03);
                } else if (inCave && signal.type == DwellerType.ENZO) {
                    level.sendParticles(ParticleTypes.SCULK_SOUL, dx, dy, dz, 3, 0.3, 0.1, 0.3, 0.03);
                } else {
                    level.sendParticles(ParticleTypes.MYCELIUM, dx, dy, dz, 5, 0.4, 0.1, 0.4, 0.02);
                }
                if (progress > 0.6f && random.nextInt(4) == 0) {
                    level.sendParticles(ParticleTypes.POOF, dx, dy, dz, 2, 0.3, 0.1, 0.3, 0.01);
                }
            }

            if (progress > 0.3f && random.nextInt(2) == 0) {
                BlockPos groundPos = signal.pos.below();
                BlockState ground = level.getBlockState(groundPos);
                if (!ground.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                            signal.pos.getX() + 0.5, signal.pos.getY(), signal.pos.getZ() + 0.5,
                            6, 0.5, 0.1, 0.5, 0.04);
                }
            }

            if (isFrancisco && progress > 0.3f && random.nextInt(5) == 0) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE,
                        cx + (random.nextDouble() - 0.5) * 5, cy + 1, cz + (random.nextDouble() - 0.5) * 5,
                        3, 0.5, 0.3, 0.5, 0.02);
            }
        }

        if (progress > 0.7f) {
            if (signal.remainingTicks == 15) {
                level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                        signal.pos.getX() + 0.5, signal.pos.getY() + 2, signal.pos.getZ() + 0.5,
                        1, 0, 0, 0, 0);
            }
            if (signal.remainingTicks == 10) {
                for (int i = 0; i < 8; i++) {
                    double bx = signal.pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 6;
                    double bz = signal.pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 6;
                    level.sendParticles(inCave ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE,
                            bx, signal.pos.getY() + 1, bz, 6, 0.5, 0.5, 0.5, 0.04);
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, bx, signal.pos.getY() + 2, bz, 2, 0.3, 0.2, 0.3, 0.02);
                }
                level.sendParticles(ParticleTypes.POOF,
                        signal.pos.getX() + 0.5, signal.pos.getY(), signal.pos.getZ() + 0.5,
                        12, 1.0, 0.3, 1.0, 0.03);
            }
            if (signal.remainingTicks <= 5) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE,
                        signal.pos.getX() + 0.5, signal.pos.getY() + 0.5, signal.pos.getZ() + 0.5,
                        4, 0.3, 0.3, 0.3, 0.02);
            }
        }
    }

    private void playSignalSound(SpawnSignal signal, boolean distant) {
        SoundEvent sound = switch (signal.type) {
            case FRANCISCO -> ModSounds.FRANCISCO_AMBIENT.get();
            case KAUAN -> signal.remainingTicks > 20 ? ModSounds.KAUAN_WHISPER.get() : ModSounds.KAUAN_LAUGH.get();
            case ENZO -> ModSounds.ENZO_BREATHE.get();
        };

        Vec3 sourcePos;
        if (distant) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = 8 + random.nextDouble() * 10;
            sourcePos = new Vec3(
                    signal.player.getX() + Math.cos(angle) * dist,
                    signal.player.getY(),
                    signal.player.getZ() + Math.sin(angle) * dist
            );
        } else {
            sourcePos = new Vec3(signal.pos.getX() + 0.5, signal.pos.getY() + 0.5, signal.pos.getZ() + 0.5);
        }

        level.playSound(null, sourcePos.x, sourcePos.y, sourcePos.z,
                sound, SoundSource.HOSTILE, distant ? 0.2f : 0.5f, 0.8f + random.nextFloat() * 0.4f);
    }

    private void doActualSpawn(SpawnSignal signal) {
        if (!ModConfig.DIRECTOR.enabled.get()) return;

        PlayerSession session = sessions.get(signal.player.getUUID());
        if (session != null && session.isSaltWardActive()) {
            emitWardBlock(signal);
            return;
        }

        var entityType = switch (signal.type) {
            case FRANCISCO -> ModEntities.FRANCISCO_DWELLER.get();
            case KAUAN -> ModEntities.KAUAN_DWELLER.get();
            case ENZO -> ModEntities.ENZO_DWELLER.get();
        };

        ModConfig.DwellerConfig dwellerConfig = switch (signal.type) {
            case FRANCISCO -> ModConfig.FRANCISCO;
            case KAUAN -> ModConfig.KAUAN;
            case ENZO -> ModConfig.ENZO;
        };

        // min_group/max_group are per-dweller, but the global simultaneous cap is
        // authoritative: it bounds how many mobs a single event may introduce.
        int minGroup = Math.max(1, dwellerConfig.minGroup.get());
        int maxGroup = Math.max(minGroup, dwellerConfig.maxGroup.get());
        // The current signal is still counted as pending, so add one to its budget.
        int budget = Math.max(1, ModConfig.DIRECTOR.maxSimultaneousDwellers.get()
                - countActiveDwellers(signal.player) + 1);
        int groupSize = Math.min(budget, minGroup
                + (maxGroup > minGroup ? random.nextInt(maxGroup - minGroup + 1) : 0));

        Difficulty diff = level.getDifficulty();
        for (int i = 0; i < groupSize; i++) {
            var entity = entityType.create(level);
            if (entity == null) continue;

            BlockPos spawnPos = signal.pos;
            if (i > 0) {
                // Spread extra group members around the telegraphed position, but
                // never replace the announced spot used for the spawn effects.
                for (int attempt = 0; attempt < 8; attempt++) {
                    BlockPos candidate = signal.pos.offset(
                            random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                    if (level.getBlockState(candidate).isAir()
                            && level.getBlockState(candidate.below()).isSolid()) {
                        spawnPos = candidate;
                        break;
                    }
                }
            }

            entity.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5,
                    random.nextFloat() * 360, 0);
            entity.setTarget(signal.player);
            // EntityType.create only constructs the mob; without addFreshEntity it is
            // never registered with the level and the director spawns nothing at all.
            level.addFreshEntity(entity);

            if (diff == Difficulty.HARD) {
                entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 6000, 1, false, false));
                entity.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 6000, 1, false, false));
            } else if (diff == Difficulty.NORMAL) {
                entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 3000, 0, false, false));
            }
        }

        boolean inForest = level.getBiome(signal.pos).is(Biomes.FOREST) || level.getBiome(signal.pos).is(Biomes.DARK_FOREST)
                || level.getBiome(signal.pos).is(Biomes.TAIGA) || level.getBiome(signal.pos).is(Biomes.BIRCH_FOREST);
        boolean inCave = signal.pos.getY() < 40 && !level.canSeeSky(signal.pos);

        // Epic spawn: explosion + shockwave particles
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER,
                signal.pos.getX() + 0.5, signal.pos.getY() + 1, signal.pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        level.sendParticles(inCave ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE,
                signal.pos.getX() + 0.5, signal.pos.getY(), signal.pos.getZ() + 0.5,
                25, 1.5, 0.5, 1.5, 0.06);
        level.sendParticles(ParticleTypes.POOF,
                signal.pos.getX() + 0.5, signal.pos.getY(), signal.pos.getZ() + 0.5,
                20, 1.0, 0.3, 1.0, 0.04);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                signal.pos.getX() + 0.5, signal.pos.getY() + 2, signal.pos.getZ() + 0.5,
                30, 2.0, 1.0, 2.0, 0.04);

        if (inForest && signal.type == DwellerType.FRANCISCO) {
            for (int i = 0; i < 20; i++) {
                level.sendParticles(ParticleTypes.ITEM_SNOWBALL,
                        signal.pos.getX() + 0.5 + random.nextDouble() * 6 - 3,
                        signal.pos.getY() + 1 + random.nextDouble() * 4,
                        signal.pos.getZ() + 0.5 + random.nextDouble() * 6 - 3,
                        4, 0.4, 0.1, 0.4, 0.03);
            }
        }

        if (inCave && signal.type == DwellerType.ENZO) {
            level.playSound(null, signal.pos.getX(), signal.pos.getY(), signal.pos.getZ(),
                    SoundEvents.AMBIENT_CAVE.get(), SoundSource.HOSTILE, 0.5f, 0.5f);
        }

        SoundEvent spawnSound = switch (signal.type) {
            case FRANCISCO -> ModSounds.FRANCISCO_ROAR.get();
            case KAUAN -> ModSounds.KAUAN_STALK.get();
            case ENZO -> ModSounds.ENZO_LAUGH.get();
        };
        level.playSound(null, signal.pos.getX(), signal.pos.getY(), signal.pos.getZ(),
                spawnSound, SoundSource.HOSTILE, 2.0f, 0.8f);

        if (signal.type == DwellerType.FRANCISCO) {
            level.playSound(null, signal.pos.getX(), signal.pos.getY(), signal.pos.getZ(),
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 1.0f, 0.6f);
        }

        if (signal.type == DwellerType.FRANCISCO) {
            signal.player.indicateDamage(signal.player.getX() - signal.pos.getX(), signal.player.getZ() - signal.pos.getZ());
        }

        if (signal.type == DwellerType.KAUAN) {
            if (!ModConfig.ACCESSIBILITY.reducedDarkness.get()) {
                signal.player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
            }
        }
    }

    private int getAdjustedCooldown() {
        Difficulty diff = level.getDifficulty();
        int min = ModConfig.DIRECTOR.minGlobalCooldown.get();
        int max = ModConfig.DIRECTOR.maxGlobalCooldown.get();
        // Random.nextInt(bound) requires bound > 0. A zero or tiny configured
        // range (e.g. min == max, or max - min < 4) would otherwise throw and
        // break the director tick. Clamp the range and every divisor so the
        // roll stays valid for all legal config values.
        int range = Math.max(1, max - min);
        return switch (diff) {
            case PEACEFUL -> 99999;
            case EASY -> min + (int)(range * 0.6) + random.nextInt(Math.max(1, range / 4));
            case NORMAL -> min + range / 3 + random.nextInt(Math.max(1, range / 3));
            case HARD -> min + random.nextInt(Math.max(1, range / 2));
            default -> min + random.nextInt(range);
        };
    }

    public void forceEvent(ServerPlayer player, DwellerType type) {
        BlockPos pos = findSpawnPosition(player, type);
        if (pos == null) return;
        beginSpawnSequence(type, player, pos);
    }

    public void setPlayerTension(ServerPlayer player, float value) {
        PlayerSession session = sessions.get(player.getUUID());
        if (session != null) session.tension = Math.max(0, Math.min(1, value));
    }

    public void activateSaltWard(ServerPlayer player) {
        PlayerSession session = getOrCreateSession(player);
        session.saltWardTicks = Math.max(session.saltWardTicks, SALT_WARD_TICKS);
        session.tension = Math.max(0, session.tension - 0.2f);
        globalCooldown = Math.max(globalCooldown, 100);
        pendingSignals.removeIf(signal -> signal.player.getUUID().equals(player.getUUID())
                && player.distanceToSqr(signal.pos.getX(), signal.pos.getY(), signal.pos.getZ()) < 64 * 64);
    }

    public void delayFrancisco(ServerPlayer player) {
        PlayerSession session = getOrCreateSession(player);
        session.franciscoDelayTicks = Math.max(session.franciscoDelayTicks, ROOT_DELAY_TICKS);
        session.familiarityFear = Math.min(1, session.familiarityFear + 0.03f);
    }

    public void delayFranciscoLong(ServerPlayer player) {
        PlayerSession session = getOrCreateSession(player);
        session.franciscoDelayTicks = Math.max(session.franciscoDelayTicks, ROOT_DELAY_TICKS * 2);
        session.tension = Math.max(0, session.tension - 0.15f);
        session.familiarityFear = Math.min(1, session.familiarityFear + 0.05f);
    }

    public void primeEnzoAmbushWard(ServerPlayer player) {
        PlayerSession session = getOrCreateSession(player);
        session.enzoAmbushWardTicks = Math.max(session.enzoAmbushWardTicks, ENZO_AMBUSH_WARD_TICKS);
        session.enzoAmbushWardCharges = Math.max(session.enzoAmbushWardCharges, 1);
    }

    public void addFlareAttention(ServerPlayer player) {
        PlayerSession session = getOrCreateSession(player);
        session.flareAttention = Math.min(1, session.flareAttention + 0.25f);
        session.familiarityFear = Math.min(1, session.familiarityFear + 0.04f);
    }

    public void addFamiliarity(ServerPlayer player, float amount) {
        PlayerSession session = getOrCreateSession(player);
        session.familiarityFear = Math.max(0, Math.min(1, session.familiarityFear + amount));
    }

    public void recordBehavior(ServerPlayer player, PlayerBehavior behavior) {
        getOrCreateSession(player).recordBehavior(behavior);
    }

    private PlayerSession getOrCreateSession(ServerPlayer player) {
        return sessions.computeIfAbsent(player.getUUID(), uuid -> new PlayerSession(player));
    }

    public void setGlobalCooldown(int ticks) { this.globalCooldown = ticks; }
    public int getGlobalCooldown() { return globalCooldown; }
    public int getPendingSignalCount() { return pendingSignals.size(); }
    public int getTickCounter() { return tickCounter; }
    public Map<UUID, PlayerSession> getSessions() { return Collections.unmodifiableMap(sessions); }

    float scaledVolume(float base) {
        return base * (float)(double)ModConfig.ACCESSIBILITY.horrorSoundScale.get();
    }

    public float getPlayerTension(ServerPlayer player) {
        PlayerSession s = sessions.get(player.getUUID());
        return s != null ? s.getTension() : 0;
    }

    public float getPlayerDreadPressure(ServerPlayer player) {
        PlayerSession s = sessions.get(player.getUUID());
        return s != null ? s.getDreadPressure() : 0;
    }

    public int getPlayerTicksSinceEvent(ServerPlayer player) {
        PlayerSession s = sessions.get(player.getUUID());
        return s != null ? tickCounter - s.lastEventTime : -1;
    }

    public int getPlayerActiveDwellers(ServerPlayer player) {
        return countActiveDwellers(player);
    }

    public DwellerType getLikelyNextDweller(ServerPlayer player) {
        PlayerSession s = sessions.get(player.getUUID());
        if (s == null) return null;
        DwellerChoice choice = selectDweller(s);
        return choice != null ? choice.type : null;
    }

    public EncounterStage getPlayerEncounterStage(ServerPlayer player) {
        PlayerSession s = sessions.get(player.getUUID());
        return s != null ? s.getEncounterStage() : EncounterStage.FIRST_SIGHTING;
    }

    public record SessionSummary(String playerName, float tension, float dreadPressure, int ticksSinceEvent,
                                 int spawnedDwellers, String stage, String likelyNext) {}

    public List<SessionSummary> getSessionSummaries() {
        return sessions.values().stream().map(s -> {
            int spawned = countSpawnedDwellers(s.player);
            int ticksSince = tickCounter - s.lastEventTime;
            DwellerChoice choice = selectDweller(s);
            String likely = choice != null ? choice.type.name().toLowerCase() : "none";
            return new SessionSummary(s.player.getName().getString(), s.getTension(), s.getDreadPressure(),
                    ticksSince, spawned, s.getEncounterStage().name(), likely);
        }).toList();
    }

    public int countSpawnedDwellers(ServerPlayer player) {
        int count = 0;
        AABB area = player.getBoundingBox().inflate(64);
        count += level.getEntitiesOfClass(FranciscoDwellerEntity.class, area,
                e -> e.isAlive() && player.equals(e.getTarget())).size();
        count += level.getEntitiesOfClass(KauanDwellerEntity.class, area,
                e -> e.isAlive() && player.equals(e.getTarget())).size();
        count += level.getEntitiesOfClass(EnzoDwellerEntity.class, area,
                e -> e.isAlive() && player.equals(e.getTarget())).size();
        return count;
    }

    public enum DwellerType {
        FRANCISCO, KAUAN, ENZO
    }

    private record DwellerChoice(DwellerType type, int weight) {}

    class SpawnSignal {
        final DwellerType type;
        final ServerPlayer player;
        final BlockPos pos;
        int remainingTicks;
        final int totalTicks;
        final int startTick;

        SpawnSignal(DwellerType type, ServerPlayer player, BlockPos pos, int prepareTicks, int startTick) {
            this.type = type;
            this.player = player;
            this.pos = pos;
            this.remainingTicks = prepareTicks;
            this.totalTicks = prepareTicks;
            this.startTick = startTick;
        }
    }

    class PlayerSession {
        final ServerPlayer player;
        float tension = 0;
        int timeAlone = 0;
        int timeInDark = 0;
        int timeStandingStill = 0;
        int lastEventTime = -99999;
        DwellerType activeDweller = null;

        int saltWardTicks = 0;
        int franciscoDelayTicks = 0;
        int enzoAmbushWardTicks = 0;
        int enzoAmbushWardCharges = 0;
        int dreadEffectCooldown = 0;
        float flareAttention = 0;

        // Fear profile categories
        float isolationFear = 0;
        float darknessFear = 0;
        float injuryFear = 0;
        float familiarityFear = 0; // increases with each encounter

        // Progressive encounter stages
        int encounterCount = 0;
        int franciscoEncounters = 0;
        int kauanEncounters = 0;
        int enzoEncounters = 0;

        // Encounter memory — tracks player behavior patterns
        int torchUsageCount = 0;
        int indoorHidingCount = 0;
        int fleeFromFranciscoCount = 0;
        int aggressiveHitsCount = 0;
        int eyeContactWithKauanCount = 0;

        DynamicEventType lastDynamicEvent = null;
        int lastDynamicEventTick = -99999;
        int dynamicChainDepth = 0;

        // Cached environmental checks (updated every 60 ticks)
        private int cachedLightSources = -1;
        private int cachedCampfires = -1;
        private int cacheUpdateTimer = 0;
        private List<BlockPos> cachedLightSourcePositions = new ArrayList<>();

        PlayerSession(ServerPlayer player) {
            this.player = player;
        }

        int getLightSources() {
            if (cachedLightSources < 0) refreshCache();
            return cachedLightSources;
        }

        int getCampfires() {
            if (cachedCampfires < 0) refreshCache();
            return cachedCampfires;
        }

        List<BlockPos> getLightSourcePositions() {
            if (cachedLightSources < 0) refreshCache();
            return cachedLightSourcePositions;
        }

        void updateCache() {
            cacheUpdateTimer++;
            if (cacheUpdateTimer >= 60) {
                refreshCache();
                cacheUpdateTimer = 0;
            }
        }

        private void refreshCache() {
            cachedLightSourcePositions = new ArrayList<>();
            BlockPos center = player.blockPosition();
            int lightCount = 0;
            int campfireCount = 0;
            // Single pass over the larger (campfire) radius. Light sources are
            // still only counted within their original radius of 8, so the
            // gameplay values are unchanged while we avoid a second scan.
            for (int x = -10; x <= 10; x++) {
                boolean nearForLight = Math.abs(x) <= 8;
                for (int z = -10; z <= 10; z++) {
                    boolean lightCell = nearForLight && Math.abs(z) <= 8;
                    for (int y = -2; y <= 2; y++) {
                        BlockPos pos = center.offset(x, y, z);
                        var state = level.getBlockState(pos);
                        if (lightCell && (state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) ||
                                state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN) ||
                                state.is(Blocks.CANDLE) || state.is(Blocks.SOUL_TORCH) ||
                                state.is(Blocks.SOUL_WALL_TORCH))) {
                            lightCount++;
                            cachedLightSourcePositions.add(pos);
                        }
                        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) campfireCount++;
                    }
                }
            }
            cachedLightSources = lightCount;
            cachedCampfires = campfireCount;
        }

        EncounterStage getEncounterStage() {
            if (encounterCount == 0) return EncounterStage.FIRST_SIGHTING;
            if (encounterCount <= 3) return EncounterStage.MID_STAGE;
            return EncounterStage.LATE_STAGE;
        }

        void recordEncounter(DwellerType type) {
            encounterCount++;
            switch (type) {
                case FRANCISCO -> franciscoEncounters++;
                case KAUAN -> kauanEncounters++;
                case ENZO -> enzoEncounters++;
            }
            // Familiarity increases with each encounter
            familiarityFear = Math.min(1, familiarityFear + 0.1f);
        }

        void recordBehavior(PlayerBehavior behavior) {
            switch (behavior) {
                case USE_TORCH -> torchUsageCount++;
                case HIDE_INDOORS -> indoorHidingCount++;
                case FLEE_FRANCISCO -> fleeFromFranciscoCount++;
                case AGGRESSIVE_HIT -> aggressiveHitsCount++;
                case EYE_CONTACT_KAUAN -> eyeContactWithKauanCount++;
            }
        }

        void update() {
            float delta = 0;

            boolean inSpawnArea = isInSpawnArea();
            boolean inLight = isInLight();
            boolean moving = isMoving();
            boolean hasAllies = hasNearbyAllies();

            tickDefenses();

            if (inSpawnArea) {
                delta -= 0.03f;
                return;
            }

            // Isolation fear
            if (!hasAllies) { timeAlone++; isolationFear = Math.min(1, isolationFear + 0.015f); delta += 0.02f; }
            else { timeAlone = Math.max(0, timeAlone - 1); isolationFear = Math.max(0, isolationFear - 0.01f); delta -= 0.02f; }

            // Darkness fear
            if (!inLight) { timeInDark++; darknessFear = Math.min(1, darknessFear + 0.012f); delta += 0.02f; }
            else { timeInDark = Math.max(0, timeInDark - 1); darknessFear = Math.max(0, darknessFear - 0.008f); delta -= 0.01f; }

            // Injury fear
            float healthRatio = player.getHealth() / player.getMaxHealth();
            if (healthRatio < 0.3f) { injuryFear = Math.min(1, injuryFear + 0.03f); delta += 0.03f; }
            else if (healthRatio < 0.5f) { injuryFear = Math.min(1, injuryFear + 0.01f); delta += 0.015f; }
            else { injuryFear = Math.max(0, injuryFear - 0.005f); }

            if (!moving) { timeStandingStill++; delta += 0.015f; }
            else { timeStandingStill = Math.max(0, timeStandingStill - 1); delta -= 0.01f; }

            // Familiarity fear decays slowly over time without encounters
            int ticksSinceEvent = tickCounter - lastEventTime;
            if (ticksSinceEvent > 2400) {
                familiarityFear = Math.max(0, familiarityFear - 0.002f);
            }

            tension = Math.max(0, Math.min(1, tension + delta));

            if (ticksSinceEvent < 600) tension *= 0.5f;
        }

        void tickDefenses() {
            if (saltWardTicks > 0) {
                saltWardTicks = Math.max(0, saltWardTicks - 10);
                tension = Math.max(0, tension - 0.015f);
            }
            if (franciscoDelayTicks > 0) {
                franciscoDelayTicks = Math.max(0, franciscoDelayTicks - 10);
            }
            if (enzoAmbushWardTicks > 0) {
                enzoAmbushWardTicks = Math.max(0, enzoAmbushWardTicks - 10);
            } else {
                enzoAmbushWardCharges = 0;
            }
            if (dreadEffectCooldown > 0) {
                dreadEffectCooldown = Math.max(0, dreadEffectCooldown - 10);
            }
            flareAttention = Math.max(0, flareAttention - 0.0025f);
        }

        void maybeEmitDreadEffect() {
            if (dreadEffectCooldown > 0 || isSaltWardActive() || isInSpawnArea() || encounterCount == 0) return;
            float dreadPressure = getDreadPressure();
            if (dreadPressure < 0.5f || random.nextFloat() > 0.06f) return;

            DynamicEventType eventType = dreadPressure > 0.75f && random.nextBoolean()
                    ? DynamicEventType.HEARTBEAT
                    : DynamicEventType.SHADOW_GLIMPSE;
            triggerDynamicEvent(this, eventType);
            dreadEffectCooldown = 300 + random.nextInt(500);
        }

        float getDreadPressure() {
            return Math.max(tension, (isolationFear + darknessFear + injuryFear + familiarityFear) / 4.0f);
        }

        boolean isSaltWardActive() {
            return saltWardTicks > 0;
        }

        boolean consumeEnzoAmbushWard() {
            if (enzoAmbushWardTicks <= 0 || enzoAmbushWardCharges <= 0) return false;
            enzoAmbushWardCharges--;
            enzoAmbushWardTicks = 0;
            tension = Math.max(0, tension - 0.1f);
            return true;
        }

        void recordDynamicEvent(DynamicEventType eventType, int tick) {
            if (lastDynamicEvent != null && tick - lastDynamicEventTick < 500) {
                dynamicChainDepth++;
            } else {
                dynamicChainDepth = 0;
            }
            lastDynamicEvent = eventType;
            lastDynamicEventTick = tick;
        }

        boolean canTriggerEvent() {
            int ticksSinceEvent = tickCounter - lastEventTime;
            return tension > 0.25f && ticksSinceEvent > 400 && !isInSpawnArea() && !isSaltWardActive();
        }

        float getEventChance() {
            Difficulty diff = level.getDifficulty();
            float base = switch (diff) {
                case PEACEFUL -> 0;
                case EASY -> 0.002f;
                case NORMAL -> 0.005f;
                case HARD -> 0.01f;
                default -> 0.003f;
            };
            // Encounter stage modifier: late stage = more frequent
            float stageMod = switch (getEncounterStage()) {
                case FIRST_SIGHTING -> 0.6f;
                case MID_STAGE -> 1.0f;
                case LATE_STAGE -> 1.5f;
            };
            return base * stageMod * (0.5f + tension * 1.5f);
        }

        float getTension() { return tension; }

        private boolean isInSpawnArea() {
            BlockPos spawn = level.getSharedSpawnPos();
            int radius = ModConfig.DIRECTOR.spawnProtectionRadius.get();
            return player.distanceToSqr(spawn.getX(), spawn.getY(), spawn.getZ()) < radius * radius;
        }

        private boolean isInLight() {
            BlockPos pos = player.blockPosition();
            return level.getBrightness(LightLayer.BLOCK, pos) > 7 ||
                    level.getBrightness(LightLayer.SKY, pos) > 7;
        }

        private boolean isMoving() {
            return player.getDeltaMovement().horizontalDistanceSqr() > 0.005;
        }

        private boolean hasNearbyAllies() {
            return !level.players().stream()
                    .filter(p -> p != player)
                    .filter(p -> p.distanceTo(player) < 24)
                    .toList()
                    .isEmpty();
        }
    }

    public enum EncounterStage {
        FIRST_SIGHTING, MID_STAGE, LATE_STAGE
    }

    public enum PlayerBehavior {
        USE_TORCH, HIDE_INDOORS, FLEE_FRANCISCO, AGGRESSIVE_HIT, EYE_CONTACT_KAUAN
    }
}
