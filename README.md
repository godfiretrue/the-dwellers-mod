# The Dwellers

Minecraft Forge 1.20.1 mod that adds three hostile dweller encounters, counterplay items, advancements, custom sounds, and GeckoLib animated entity models.

## Features

- Francisco Dweller, including a Worldroot Colossus boss phase.
- Kauan Dweller stalker encounter.
- Enzo Dweller ambush encounter.
- Counterplay items such as Salt Ward, Echo Bell, Root Charm, Cave Flare, Veil Lantern, Root Totem, and Claw Talisman.
- English and Brazilian Portuguese localization files.
- Forge data assets for recipes, loot tables, advancements, tags, sounds, models, textures, and animations.

## Requirements

- Java 17
- Minecraft Forge 1.20.1, version 47.x
- GeckoLib Forge 1.20.1, version 4.4 or newer
- Gradle wrapper included in this repository

## Build

On Windows:

```powershell
.\gradlew.bat build
```

The built mod jar is written to `build/libs/`.

## Configuration

Forge writes `config/the_dwellers-common.toml` on first launch. All values are
read through `ModConfig`, and the mod logs a warning and repairs invalid
combinations (for example a cooldown whose minimum is not below its maximum).

| Section | Option | Default | Meaning |
| --- | --- | --- | --- |
| `director` | `enabled` | `true` | Master switch for the Horror Director. While enabled, natural dweller spawning is disabled and only the director, commands, and spawn eggs create dwellers. |
| `director` | `spawn_protection_radius` | `48` | Blocks around world spawn kept free of director spawns (0–256). |
| `director` | `enable_spawn_signals` | `true` | Play sounds and particles before a dweller appears. |
| `director` | `min_global_cooldown` / `max_global_cooldown` | `1200` / `3600` | Ticks between director events (20 ticks = 1 second). The bounds are clamped so the range is never empty. |
| `director` | `max_simultaneous_dwellers` | `1` | Maximum dwellers targeting one player at once (1–5). |
| `director` | `allowed_dimensions` | `["minecraft:overworld"]` | Dimension ids eligible for spawns; empty means all. |
| `director` | `allowed_biome_tags` / `forbidden_biome_tags` | `[]` / `["minecraft:is_ocean", "minecraft:is_river", "minecraft:is_beach"]` | Biome tags used as allowlist/denylist. |
| `francisco`, `kauan`, `enzo` | `enabled` | `true` | Whether that dweller can be spawned by the director. |
| `francisco`, `kauan`, `enzo` | `spawn_weight` | `3`, `5`, `4` | Relative spawn chance (0–100). |
| `francisco`, `kauan`, `enzo` | `min_group` / `max_group` | `1 / 2`, `1 / 1`, `1 / 1` | Group size range used by the director. |
| `francisco`, `kauan`, `enzo` | `health_multiplier`, `damage_multiplier`, `speed_multiplier` | `1.0` | Scales that dweller's health, attack damage and movement speed (0.1–5.0). |
| `francisco_boss` | `enabled`, `requires_full_moon` | `true`, `true` | Enable the Worldroot Colossus phase and whether it requires a full moon. |
| `francisco_boss` | `max_health`, `damage_multiplier` | `2.5`, `1.5` | Boss health multiplier (1.5–5.0) and attack damage multiplier (1.0–3.0). |
| `francisco_boss` | `armor_with_cores`, `armor_without_cores` | `24.0`, `8.0` | Boss armor while cores are alive versus after they break. |
| `francisco_boss` | `griefing`, `max_blocks_per_attack` | `true`, `8` | Whether the boss breaks terrain and how many blocks one attack may remove. |
| `francisco_boss` | `music_enabled`, `boss_reset_distance` | `true`, `80.0` | Boss music toggle and the distance at which the fight resets. |
| `stalking` | `meter_gain_per_tick`, `meter_loss_on_look_per_tick` | `0.005`, `0.015` | How quickly Kauan's stalk meter fills while unseen and drains while watched. |
| `accessibility` | `reduced_darkness`, `reduced_boss_fog`, `reduced_boss_music` | `false` | Reduce horror darkness, boss fog and boss music. |
| `accessibility` | `horror_sound_scale` | `1.0` | Horror sound volume multiplier (0.0 = silent, 1.0 = full). |
| `francisco` | `allow_griefing`, `block_blacklist` | `true`, `[]` | Normal-form block breaking and an extra list of block registry names Francisco will never break. |

Blocks tagged `the_dwellers:francisco_unbreakable` are protected regardless of
the blacklist.

## Development

Useful Gradle tasks:

```powershell
.\gradlew.bat runClient
.\gradlew.bat runServer
.\gradlew.bat runData
```

The Forge mod id is `the_dwellers`, the archive base name is `the_dwellers`, and the current project version is `2.0.0`.
