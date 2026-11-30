package com.dwellers.mod.config;

import com.dwellers.mod.DwellersMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

import java.util.Arrays;
import java.util.List;

@Mod.EventBusSubscriber(modid = DwellersMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final DirectorConfig DIRECTOR = new DirectorConfig(BUILDER);
    public static final DwellerConfig FRANCISCO = new DwellerConfig(BUILDER, "francisco", true, 3, 1, 2);
    public static final DwellerConfig KAUAN = new DwellerConfig(BUILDER, "kauan", true, 5, 1, 1);
    public static final DwellerConfig ENZO = new DwellerConfig(BUILDER, "enzo", true, 4, 1, 1);

    public static final FranciscoBossConfig FRANCISCO_BOSS = new FranciscoBossConfig(BUILDER);

    public static final AccessibilityConfig ACCESSIBILITY = new AccessibilityConfig(BUILDER);

    public static final StalkingConfig STALKING = new StalkingConfig(BUILDER);

    public static final ForgeConfigSpec.BooleanValue ALLOW_GRIEFING = BUILDER
            .comment("Allow Francisco to break blocks")
            .define("francisco.allow_griefing", true);

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLOCK_BLACKLIST = BUILDER
            .comment("Additional blocks Francisco will never break (registry names). Also uses the_dwellers:francisco_unbreakable tag.")
            .defineList("francisco.block_blacklist",
                    Arrays.asList(),
                    o -> o instanceof String);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    public static class DirectorConfig {
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.IntValue spawnProtectionRadius;
        public final ForgeConfigSpec.BooleanValue enableSpawnSignals;
        public final ForgeConfigSpec.IntValue minGlobalCooldown;
        public final ForgeConfigSpec.IntValue maxGlobalCooldown;
        public final ForgeConfigSpec.IntValue maxSimultaneousDwellers;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> allowedDimensions;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> allowedBiomeTags;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> forbiddenBiomeTags;

        DirectorConfig(ForgeConfigSpec.Builder builder) {
            builder.push("director");
            enabled = builder
                    .comment("Enable the Horror Director system (controls all dweller spawning)")
                    .define("enabled", true);
            spawnProtectionRadius = builder
                    .comment("Radius around world spawn where dwellers won't spawn (blocks)")
                    .defineInRange("spawn_protection_radius", 48, 0, 256);
            enableSpawnSignals = builder
                    .comment("Play anticipation effects (sounds/particles) before dwellers appear")
                    .define("enable_spawn_signals", true);
            minGlobalCooldown = builder
                    .comment("Minimum ticks between dweller events (20 ticks = 1 second)")
                    .defineInRange("min_global_cooldown", 1200, 100, 24000);
            maxGlobalCooldown = builder
                    .comment("Maximum ticks between dweller events")
                    .defineInRange("max_global_cooldown", 3600, 200, 48000);
            maxSimultaneousDwellers = builder
                    .comment("Max dwellers that can target the same player at once")
                    .defineInRange("max_simultaneous_dwellers", 1, 1, 5);
            allowedDimensions = builder
                    .comment("Dimension IDs where the director can spawn dwellers (empty = all dimensions)")
                    .defineList("allowed_dimensions",
                            Arrays.asList("minecraft:overworld"),
                            o -> o instanceof String);
            allowedBiomeTags = builder
                    .comment("Biome tag IDs that allow dweller spawning (empty = all biomes)")
                    .defineList("allowed_biome_tags",
                            Arrays.asList(),
                            o -> o instanceof String);
            forbiddenBiomeTags = builder
                    .comment("Biome tag IDs that block dweller spawning")
                    .defineList("forbidden_biome_tags",
                            Arrays.asList("minecraft:is_ocean", "minecraft:is_river", "minecraft:is_beach"),
                            o -> o instanceof String);
            builder.pop();
        }
    }

    public static class DwellerConfig {
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.IntValue spawnWeight;
        public final ForgeConfigSpec.IntValue minGroup;
        public final ForgeConfigSpec.IntValue maxGroup;
        public final ForgeConfigSpec.DoubleValue healthMultiplier;
        public final ForgeConfigSpec.DoubleValue damageMultiplier;
        public final ForgeConfigSpec.DoubleValue speedMultiplier;

        DwellerConfig(ForgeConfigSpec.Builder builder, String name, boolean defaultEnabled,
                      int defaultWeight, int defaultMin, int defaultMax) {
            builder.push(name);
            enabled = builder
                    .comment("Enable " + name + " dweller spawning")
                    .define("enabled", defaultEnabled);
            spawnWeight = builder
                    .comment("Spawn weight (higher = more common)")
                    .defineInRange("spawn_weight", defaultWeight, 0, 100);
            minGroup = builder
                    .comment("Minimum group size")
                    .defineInRange("min_group", defaultMin, 0, 10);
            maxGroup = builder
                    .comment("Maximum group size")
                    .defineInRange("max_group", defaultMax, 1, 10);
            healthMultiplier = builder
                    .comment("Multiplier for this dweller's maximum health (1.0 = default)")
                    .defineInRange("health_multiplier", 1.0, 0.1, 5.0);
            damageMultiplier = builder
                    .comment("Multiplier for this dweller's attack damage (1.0 = default)")
                    .defineInRange("damage_multiplier", 1.0, 0.1, 5.0);
            speedMultiplier = builder
                    .comment("Multiplier for this dweller's movement speed (1.0 = default)")
                    .defineInRange("speed_multiplier", 1.0, 0.1, 5.0);
            builder.pop();
        }
    }

    public static class FranciscoBossConfig {
        public final ForgeConfigSpec.BooleanValue enabled;
        public final ForgeConfigSpec.BooleanValue requiresFullMoon;
        public final ForgeConfigSpec.DoubleValue maxHealth;
        public final ForgeConfigSpec.DoubleValue damageMultiplier;
        public final ForgeConfigSpec.DoubleValue armorWithCores;
        public final ForgeConfigSpec.DoubleValue armorWithoutCores;
        public final ForgeConfigSpec.BooleanValue griefing;
        public final ForgeConfigSpec.IntValue maxBlocksPerAttack;
        public final ForgeConfigSpec.BooleanValue musicEnabled;
        public final ForgeConfigSpec.DoubleValue bossResetDistance;

        FranciscoBossConfig(ForgeConfigSpec.Builder builder) {
            builder.push("francisco_boss");
            enabled = builder
                    .comment("Enable the Francisco Dweller boss phase (Worldroot Colossus)")
                    .define("enabled", true);
            requiresFullMoon = builder
                    .comment("Require a full moon for Francisco to transform into boss form")
                    .define("requires_full_moon", true);
            maxHealth = builder
                    .comment("Max health of the boss form (multiplier of normal health)")
                    .defineInRange("max_health", 2.5, 1.5, 5.0);
            damageMultiplier = builder
                    .comment("Damage multiplier for boss attacks")
                    .defineInRange("damage_multiplier", 1.5, 1.0, 3.0);
            armorWithCores = builder
                    .comment("Armor value while any core is active")
                    .defineInRange("armor_with_cores", 24.0, 0.0, 60.0);
            armorWithoutCores = builder
                    .comment("Armor value when all cores are destroyed")
                    .defineInRange("armor_without_cores", 8.0, 0.0, 60.0);
            griefing = builder
                    .comment("Allow boss to break blocks during attacks")
                    .define("griefing", true);
            maxBlocksPerAttack = builder
                    .comment("Maximum blocks broken per boss attack")
                    .defineInRange("max_blocks_per_attack", 8, 0, 30);
            musicEnabled = builder
                    .comment("Play boss music during the boss fight")
                    .define("music_enabled", true);
            bossResetDistance = builder
                    .comment("Distance at which the boss resets and stops chasing (blocks)")
                    .defineInRange("boss_reset_distance", 80.0, 40.0, 200.0);
            builder.pop();
        }
    }

    public static class AccessibilityConfig {
        public final ForgeConfigSpec.BooleanValue reducedDarkness;
        public final ForgeConfigSpec.DoubleValue horrorSoundScale;
        public final ForgeConfigSpec.BooleanValue reducedBossFog;
        public final ForgeConfigSpec.BooleanValue reducedBossMusic;

        AccessibilityConfig(ForgeConfigSpec.Builder builder) {
            builder.push("accessibility");
            reducedDarkness = builder
                    .comment("Reduce blindness/darkness effects from horror events (default: false)")
                    .define("reduced_darkness", false);
            horrorSoundScale = builder
                    .comment("Scale factor for horror sound volumes (0.0 = silent, 1.0 = full, default: 1.0)")
                    .defineInRange("horror_sound_scale", 1.0, 0.0, 1.0);
            reducedBossFog = builder
                    .comment("Reduce boss screen fog/darkness effects (default: false)")
                    .define("reduced_boss_fog", false);
            reducedBossMusic = builder
                    .comment("Disable boss music during the Worldroot Colossus fight (default: false)")
                    .define("reduced_boss_music", false);
            builder.pop();
        }
    }

    public static class StalkingConfig {
        public final ForgeConfigSpec.DoubleValue meterGainPerTick;
        public final ForgeConfigSpec.DoubleValue meterLossOnLookPerTick;

        StalkingConfig(ForgeConfigSpec.Builder builder) {
            builder.push("stalking");
            meterGainPerTick = builder
                    .comment("How fast Kauan's stalk meter fills while unseen, per tick. Lower = longer stalk before an attack.")
                    .defineInRange("meter_gain_per_tick", 0.005, 0.0005, 0.05);
            meterLossOnLookPerTick = builder
                    .comment("How fast the stalk meter drops while the player watches Kauan, per tick")
                    .defineInRange("meter_loss_on_look_per_tick", 0.015, 0.0005, 0.1);
            builder.pop();
        }
    }

    public static final TagKey<Block> FRANCISCO_UNBREAKABLE =
            TagKey.create(Registries.BLOCK, new ResourceLocation(DwellersMod.MOD_ID, "francisco_unbreakable"));

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        validateConfig();
    }

    private static void validateConfig() {
        if (DIRECTOR.minGlobalCooldown.get() > DIRECTOR.maxGlobalCooldown.get()) {
            DwellersMod.LOGGER.warn("Director min_global_cooldown ({}) exceeds max_global_cooldown ({}), swapping values",
                    DIRECTOR.minGlobalCooldown.get(), DIRECTOR.maxGlobalCooldown.get());
            int temp = DIRECTOR.minGlobalCooldown.get();
            DIRECTOR.minGlobalCooldown.set(DIRECTOR.maxGlobalCooldown.get());
            DIRECTOR.maxGlobalCooldown.set(temp);
        }
        // A zero-width range would make the director's random cooldown roll
        // degenerate. Keep at least one tick of spread between min and max.
        if (DIRECTOR.minGlobalCooldown.get() >= DIRECTOR.maxGlobalCooldown.get()) {
            int adjusted = DIRECTOR.minGlobalCooldown.get() + 1;
            DwellersMod.LOGGER.warn("Director cooldown min >= max, raising max_global_cooldown to {}", adjusted);
            DIRECTOR.maxGlobalCooldown.set(adjusted);
        }
        if (FRANCISCO.minGroup.get() > FRANCISCO.maxGroup.get()) {
            DwellersMod.LOGGER.warn("Francisco min_group ({}) exceeds max_group ({}), setting min to max",
                    FRANCISCO.minGroup.get(), FRANCISCO.maxGroup.get());
            FRANCISCO.minGroup.set(FRANCISCO.maxGroup.get());
        }
        if (KAUAN.minGroup.get() > KAUAN.maxGroup.get()) {
            DwellersMod.LOGGER.warn("Kauan min_group ({}) exceeds max_group ({}), setting min to max",
                    KAUAN.minGroup.get(), KAUAN.maxGroup.get());
            KAUAN.minGroup.set(KAUAN.maxGroup.get());
        }
        if (ENZO.minGroup.get() > ENZO.maxGroup.get()) {
            DwellersMod.LOGGER.warn("Enzo min_group ({}) exceeds max_group ({}), setting min to max",
                    ENZO.minGroup.get(), ENZO.maxGroup.get());
            ENZO.minGroup.set(ENZO.maxGroup.get());
        }
        if (FRANCISCO.spawnWeight.get() == 0 && KAUAN.spawnWeight.get() == 0 && ENZO.spawnWeight.get() == 0) {
            DwellersMod.LOGGER.warn("All dweller spawn weights are zero! Director will never spawn anything.");
        }
    }

    public static boolean isBlockBlacklisted(Block block) {
        // Check tag first
        if (block.builtInRegistryHolder().is(FRANCISCO_UNBREAKABLE)) return true;
        // Then check config list
        ResourceLocation id = block.builtInRegistryHolder().key().location();
        return BLOCK_BLACKLIST.get().contains(id.toString());
    }
}
