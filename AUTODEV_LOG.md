# AUTODEV Log — the-dwellers-mod 4hr Sprint

> Append-only chronological record. Each entry: task id, what changed, why,
> verification evidence (build result), and commit hash. Read before selecting work.

## Phase 0 — Discovery & Setup

- Created branch `autodev/4hr-sprint` from `main` (working tree was clean).
- Identified stack: Minecraft Forge 1.20.1, Java 17, official mappings, GeckoLib 4.4.2, mod id `the_dwellers`, version 2.0.0.
- Mapped source tree: 3 dweller entities, 4 AI goals, HorrorDirector, ModConfig, 11 items, 4 registration classes, client models/renderers, command, sounds/animations/geo/lang data.
- Grep for TODO/FIXME/XXX/HACK/System.out/printStackTrace: none found (clean).
- Categorized 30 atomic tasks into 5 tracks in AUTODEV_BACKLOG.md.
- Baseline build (before any edits): `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 5m 17s** (Gradle 8.5 downloaded on first run). PowerShell exit code 1 is a stderr-as-error artifact from `Tee-Object`; build text confirms success.

## Task Log

- **T1-01 + T1-04** — `31f4540` — `fix: guard director cooldown roll against invalid config ranges`
  - Reason: `Random.nextInt(bound)` throws for `bound <= 0`. With `min == max` (legal per config bounds) or `max - min < 4`, the EASY/NORMAL/HARD divisors `range/4`, `/3`, `/2` become 0 and crash the director tick. Defense in depth: config validation now raises `max` to `min + 1` when `min >= max`.
  - Files: `HorrorDirector.java` (clamp range + divisors), `ModConfig.java` (validateConfig guard).
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 30s**.

- **T1-02 + T2-08** — `fb09594` — `fix: award boss defeat advancement before clearing target`
  - Reason: `getDeathSound()` called `setTarget(null)` then checked `getTarget() instanceof ServerPlayer`, so the advancement was unreachable. Captured `var victim = getTarget()` before clearing. T2-08 verified: `die()` awards the survive advancement before `super.die(source)`, so it is correct as-is (no code change).
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 24s**.

- **T1-03** — `e720ccc` — `fix: release HorrorDirector instances on level unload and server stop`
  - Reason: static `INSTANCES` map grew forever across dimension unloads/restarts in one JVM. Added `LevelEvent.Unload` handler (removes the director + clears sessions/signals) and `ServerStoppedEvent` handler. Note: `WeakHashMap` would NOT work — each director holds a strong ref to its `ServerLevel` key, creating a strong key→value→key cycle. Forge 1.20.1 uses `net.minecraftforge.event.level.LevelEvent.Unload` with `getLevel()` (not the old `event.world.WorldEvent`/`getWorld()`); first build attempt failed on that import and was corrected.
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 22s**.

- **T2-01** — `696354c` — `fix: only apply boss recovery after heavy attacks`
  - Reason: `selectedAttack = -1` was assigned before `if (selectedAttack != AT_MELEE_COMBO)`, so the check always compared `-1` and the boss entered recovery after every attack, including light combos. Preserved the executed id in a local `executed`.
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 22s**.

- **T1-05** — `7ac1a8b` — `fix: register commands on the Forge event bus`
  - Reason: `RegisterCommandsEvent` fires on the FORGE bus but `DwellerCommand` used the default MOD bus, so `/thedwellers` was never registered. Audited all 6 `@Mod.EventBusSubscriber` classes: ClientModEvents/ModConfig/ModEntities/ModCreativeTab correctly use MOD, HorrorDirector correctly uses FORGE.
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 21s**.

- **T2-02, T2-03, T2-04, T2-06** — `31feab4` — `refactor: remove dead code and fix ambush cooldown side effect`
  - Reason: `startTransform()` had a no-op `setTarget(getTarget())`; `musicTick`, `emergencyComboStep`, `emergencyComboTimer` were never read; `AmbushGoal.canUse()` mutated `ambushCooldown` (goal predicates must be side-effect free) and an unused `distracted` local was computed. Replaced the countdown with an absolute `ambushReadyTick` timestamp so it still elapses while the goal is inactive.
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 23s**.

- **T2-05** — `2f941df` — `fix: restore Kauan vanish-and-reappear instead of discarding`
  - Reason: `StalkerGoal.doDisappear()` called `entity.discard()`, permanently deleting the mob and making `DISAPPEARED`, `handleDisappeared()` and `findReappear()` unreachable. Restored intended behavior: stay invisible, stop navigation, let `canContinueToUse()` keep the goal alive through DISAPPEARED, exclude that phase from the freeze check, and restore visibility unconditionally when the timer ends (even if no valid reappear spot was found). `Kauan.hurt()` still deliberately discards on a player hit — that is counterplay and was left alone.
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 21s**.

- **T2-07** — `900cf40` — `fix: guard unbreakable blocks and correct break particles`
  - Reason: tag-based break path had no explicit negative-hardness guard (bedrock/barrier), and the particle block state was read after `destroyBlock` so it had become air. Added `liquid()`/hardness guard and captured the state before breaking.
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 21s**.

- **T3-01, T3-02, T3-03, T3-05, T3-06** — `130dad9` — `perf: fix director cache cadence and merge block scans`
  - Reason: `updateCache()` was called only every 10 ticks while its counter targeted 60, giving a 600-tick refresh instead of the documented 60. Merged the separate 21x21x5 campfire and 17x17x5 light-source scans into one pass over the larger radius (exact original radii preserved via an inner check), skipping dead players before session creation, and removed the always-false `isClientSide` check plus redundant cast in `triggerDynamicEvent` (`level` is a final `ServerLevel` field).
  - Verification: `./gradlew.bat build --no-daemon` → **BUILD SUCCESSFUL in 23s**.

- **T3-04** — audit only (no commit) — client/server safety verified
  - Reason: audited all 11 `(ServerLevel)`/`server()`/`(ServerPlayer)` cast sites in entity code. `Kauan.tick()` and `Francisco.handleBossMusic()` both return on `level().isClientSide` before any server cast; `hurt()`/`doHurtTarget()` and AI goals are server-only. No unsafe client-side casts found.

- **T4-01, T4-02** - `1e6e5b4` - `feat: expose dweller stats and stalk timing in config`
  - Reason: health/attack/speed multipliers were hardcoded in each entity's `createAttributes()`, and Kauan's stalk meter gain/loss were magic numbers. Added `health_multiplier`, `damage_multiplier`, `speed_multiplier` to each `DwellerConfig` section and a new `stalking` section with `meter_gain_per_tick` / `meter_loss_on_look_per_tick`, then wired all five into the entity attribute suppliers and Kauan's tick. Defaults preserve original behavior exactly (1.0 multipliers, 0.005 gain, 0.015 loss).
  - Note: first build attempt failed with `incompatible types: Double cannot be converted to float` on the two `Math.max/min` lines; fixed by using `Double.floatValue()` on the config value and float literals in `Math.max/min`. Build failure count for this task: 1/3.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 24s**.

- **T4-03, T4-04** - audit only (no separate commit) - content integrity verified
  - `sounds.json` has 61 keys, `ModSounds` has 61 `reg(...)` calls and there are 61 `.ogg` files; the three sets are identical. All 61 subtitle keys exist in both language files.
  - `en_us.json` and `pt_br.json` both contain exactly 191 keys with no missing or extra keys in either direction. No translation changes needed.

- **T4-05** - `844a916` - `fix: add missing item textures and spawn egg models`
  - Reason: all 18 item models referenced `the_dwellers:item/<name>` textures, but the mod had only four entity textures, so every custom item rendered as a missing-texture placeholder. The three `ForgeSpawnEggItem` registrations had no model at all (Forge handles egg colors via its own color handler, but the model still has to exist).
  - Fix: generated 18 distinct 16x16 pixel-art icons (six colour-coded ancient pages, plus one icon per counterplay item / trophy) and added three spawn-egg models parenting `minecraft:item/template_spawn_egg`. Verified all 49 resource JSON files parse and every mod item model texture resolves.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 2m 33s** (resource-heavy rebuild).

- **T4-06** - audit only - data integrity verified
  - All 10 advancement parents resolve to existing files, all title/description translation keys exist in both languages, all mod icons/ingredient/result items are registered, and the three entity loot tables are named after their registered entity ids (`francisco_dweller`, `kauan_dweller`, `enzo_dweller`), matching vanilla `LivingEntity.getLootTable()`.

- **T4-07** - `2d21635` - `fix: make Francisco boss advancements reachable in play`
  - Reason: `witness_francisco_boss` and `encounter_francisco` used `minecraft:impossible` triggers and were never granted by code. Because `break_worldroot_core`, `defeat_worldroot_colossus` and `survive_worldroot_colossus` hang off that branch, the entire narrative boss chain was effectively unobtainable.
  - Fix: added a `awardMilestone(ServerPlayer, String)` helper that grants all remaining criteria of a named mod advancement, called it from `startSeenByPlayer` (encounter, plus witness when the boss is active) and from `startTransform` for nearby players who watch the transformation.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 1m 7s**.

- **T5-01** - `5ad0cfc` - `docs: document configuration options and defaults`
  - Reason: the README listed features but gave no guidance for the large TOML config added earlier in the sprint. Added a `Configuration` section documenting `config/the_dwellers-common.toml` and every option with its default: director toggles/cooldowns/dimension+biome filters, per-dweller spawn and stat multipliers, boss tuning, stalking meter rates, accessibility switches, griefing/blacklist and the unbreakable block tag.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 55s**.

- **T5-02** - `4d29dd5` - `refactor: tighten dweller command arguments and feedback`
  - Reason: `forceSpawn()` matched dweller names by substring (`path.contains("francisco")`), so an unrelated namespace such as `other:francisco_like` would be accepted. Now requires the `the_dwellers` namespace and an exact name after stripping `_dweller`, and reports valid names on failure. Also raised the `cooldown` argument cap from 24000 to 48000 to match `ModConfig` and removed a duplicated `getLikelyNextDweller()` call in `debug()`. Permission level 2 for the root command was audited and left unchanged.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 29s**.

- **T5-03** - `26ccc9a` - `fix: keep Francisco renderer scale from leaking to other entities`
  - Reason: `ClientModEvents` and all three model files audited clean. Found a real client bug in `FranciscoDwellerRenderer.render()`: it scaled the pose stack before calling `super.render()`, but GeckoLib 4.4.2's `GeoEntityRenderer.render` pushes/pops its own pose, so the extra scale persisted and distorted every entity rendered after Francisco. Wrapped the scale in `poseStack.pushPose()` / `poseStack.popPose()` with an explanatory comment.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 24s**.

- **T5-04** - audit only (no code change) - no debug leftovers
  - Scanned every `.java`, `.json` and `.toml` under `src` for `TODO`, `FIXME`, `XXX`, `HACK`, `System.out`, `System.err` and `printStackTrace`. No matches in Java source or config/data files. The only regex hits were two Portuguese lore strings in `lang/pt_br.json` ("Todo amuleto...") - false positives, left unchanged.

- **T5-06** - `c29373d` - `fix: apply dweller stat multipliers at spawn time`
  - Reason: `ModEntities.onAttributeCreate()` builds one shared `AttributeSupplier` per entity from static `createAttributes()` during `EntityAttributeCreationEvent`, before the config file is read. Multipliers read there would be baked in as defaults and could never change. Additionally, Francisco rewrote MOVEMENT_SPEED every tick in `aiStep()` and set speed/damage in `enterFinalRage()`, which would overwrite any constructor-level multiplier.
  - Fix: `createAttributes()` now holds plain vanilla defaults; each entity constructor applies `health/damage/speed_multiplier` to its own attribute instance and resets health to the new max. Francisco's four runtime `setBaseValue()` sites (chase, idle, final rage) now multiply their literals by the same config value. `finishTransform()` derives boss health from the already-multiplied `getMaxHealth()`, so the boss health multiplier is applied exactly once.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 37s**.

- **T5-05** - verification only (no separate commit) - final build and tree check
  - `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 19s**; `git status --short` empty (clean working tree).

- **T5-07** - `4b6d50f` - `fix: add director-spawned dwellers to the world`
  - Reason: `HorrorDirector.doActualSpawn()` constructed the entity with `entityType.create(level)`, positioned it, set its target, played all the spawn VFX/SFX, and then returned. In Minecraft `EntityType.create(Level)` only constructs the entity object; it must be registered with the level via `addFreshEntity`. As a result the HorrorDirector - the mod's primary spawning system - never spawned a single dweller. All VFX fired with no mob behind them.
  - Fix: added `level.addFreshEntity(entity);` immediately after positioning and target assignment, before difficulty buffs/effects are applied.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 24s**.

- **T5-08** - `4db3266` - `fix: respect zero spawn weights in director selection`
  - Reason: environment modifiers can truncate weights to zero but zero-weight candidates were still added to the pool. With all weights zero, `Math.max(1, totalWeight)` made `nextInt` return 0 and the loop fell through to `return candidates.get(last)`, so setting every spawn weight to 0 still spawned a dweller - contradicting the config warning.
  - Fix: early return when all three configured weights are <= 0, filter non-positive candidates after modifiers, use the now-guaranteed-positive `totalWeight` directly, and return null instead of a zero-weight fallback. All three callers already handle null.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 27s**.

- **T5-09** - `dd0fc66` - `fix: honor reduced boss music accessibility setting`
  - Reason: config audit with a corrected regex (`\.field\b`, since real usage is `ModConfig.X.field.get()`) showed `reduced_boss_music` had zero reads outside `ModConfig.java`: the accessibility option was exposed in the config file and README but did nothing. `min_group`, `max_group` were also unread (T5-10); `BLOCK_BLACKLIST` and `FRANCISCO_UNBREAKABLE` are read inside `ModConfig.isBlockBlacklisted()` so those are fine.
  - Fix: `handleBossMusic()` now treats `reducedBossMusic` like `musicEnabled` and, if a track had already started, sends stop packets for the loop/final tracks and resets `musicStarted`/`lastMusicState` before returning.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 25s**.

- **T5-10** - `d610f5b` - `fix: honor dweller group size config in director spawns`
  - Reason: an audit of all `ModConfig` fields showed `minGroup`/`maxGroup` were declared and validated but never read, so every director event always spawned exactly one dweller regardless of configuration.
  - Fix: `doActualSpawn()` now resolves the matching `DwellerConfig`, clamps `maxGroup >= minGroup >= 1`, picks a group size in that range, and caps it by the global `max_simultaneous_dwellers` budget (adding one because the current pending signal is counted). Extra members are offset up to two blocks around the announced point without replacing the telegraphed spawn effects; difficulty buffs apply to each spawned mob. With default `max_simultaneous_dwellers = 1` the behavior is unchanged (one mob).
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 27s**.

- **T5-11** - `5fae840` - `fix: respect mobGriefing gamerule when dwellers break blocks`
  - Reason: all block-breaking paths (`BreakBlockGoal` plus Francisco's boss slam, cone break, foliage damage, forest chase, entrance breaking and torch extinguishing) only checked the mod's own config flags, so dwellers kept destroying blocks even with the vanilla `mobGriefing` gamerule disabled. Added a `canGrief()` helper reading `GameRules.RULE_MOBGRIEFING` and combined it with every existing config check. Torch extinguishing is gated too: with mobGriefing off, no block should be removed, even as counterplay.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 38s**.

- **T5-12** - closed as invalid (no commit, no code change) - false-positive audit finding
  - A previous audit claimed `src/main/java/com/dwellers/mod/item/SonarItem.java` existed but was unregistered. Direct verification (`Get-ChildItem -Recurse src/main/java -Filter "*Sonar*"` and `Select-String -Pattern "Sonar|sonar"` over all Java sources) returned no results: there is no SonarItem class anywhere in the repo. Marked the task complete with an explanatory note rather than leaving a permanently unchecked, impossible task. No build run needed because no source was changed.

- **T5-13** - `af427cf` - `feat: mix distant horror sounds at lower volume`
  - Reason: `sounds.json` declared 61 sound events but none had a `volume` field, so distant/ambient cues were mixed at full strength regardless of the in-code attenuation. Added conservative volume values (0.45-0.80) to 25 distant/ambient events (distant steps/roars/whispers, breathing, presence, torch flicker, branch/wood creaks, false footsteps, heartbeat, static pulse, cave air, light-fail sting); close-range stings, impacts and boss music remain at 1.0. All 61 subtitle keys, sound ids and registrations preserved.
  - Verification: `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 25s**.

## Sprint Complete - Final Verification (2026-12-02)

- All tasks T1-01 through T5-13 are [x] in AUTODEV_BACKLOG.md and recorded in this log.
- Exhaustive deeper audits after the backlog was exhausted found NO further verified bugs: entity AI goals, Kauan/Enzo/Francisco behavior, save-data guards, dynamic-event state tracking, animation names/bone targets, geo model texture dimensions (128x128), localization keys, loot tables/recipes/advancements, sound assets, metadata/logo, boss-event lifecycle, spawn rules, and config value usage. All suspected issues were disproven on disk and deliberately NOT turned into tasks.
- Final `./gradlew.bat build --no-daemon` -> **BUILD SUCCESSFUL in 29s**; `git status --short` empty (clean working tree).
- Branch `autodev/4hr-sprint` is ready for review/merge.

### T6-01 [FEATURE] - Wire unused dweller animations into controllers

- Wired 10 already-authored but previously unreferenced GeckoLib animations into the three entity controllers (no new art assets needed).
- Enzo: `run` when `getLimbSwingAmount() > 0.5f` while moving, `retreat` on `ambushPhase == RETREAT` (split from the old shared `disappear` branch), `rage` when hunting a target below 30% health.
- Kauan: `being_watched_frozen` on `StalkPhase.FROZEN` (was generic `stalk`), `rage` on `StalkPhase.RAGE` (was generic `attack`), `run` when moving fast.
- Francisco (normal): `attack` PLAY_ONCE while swinging; `destructive_slam` PLAY_ONCE while `destructiveSlamAnimTicks > 0` (set in `doDestructiveSlam()`, decremented in `aiStep()`).
- Francisco (boss): added attack-animation IDs 6 (`boss_slam`) and 7 (`boss_shockwave`) used in the early boss phase; final rage keeps the double/stomp variants (2/3).
- Verification: `./gradlew.bat build --no-daemon` -> BUILD SUCCESSFUL in 36s.
- Code commit: `feat: wire unused dweller animations into controllers`.
## T6-02 / T6-03 - animation debug fixes (2026-12-02)

Follow-up debug of the T6-01 animation-wiring feature (commit ab26590) found two real bugs:

- T6-02 [HIGH] Kauan rage animation was unreachable: `StalkPhase.RAGE` was never assigned by StalkerGoal or Kauan.tick(), so `isRaging()` was permanently false. Fixed in `KauanDwellerEntity.tick()` by setting `stalkPhase = StalkPhase.RAGE` when the stalker has a target, is not looking at it, and is below 30% health (and not already FLEEING/DISAPPEARED); it restores to STALKING once healed. The controller already maps RAGE to `animation.kauan_dweller.rage`.
- T6-03 [HIGH] New run animations played for all movement: GeckoLib 4.4.2 builds `AnimationState` with `walkAnimation.speed(partialTick)` as `limbSwingAmount`, and vanilla `LivingEntity` saturates that at 1.0 for any movement >= 0.25 blocks/tick. Dwellers move 0.42-0.5 blocks/tick, so `getLimbSwingAmount() > 0.5f` was effectively always true and `walk` was unreachable. Replaced with deterministic state-based signals: Kauan runs only while `stalkPhase == FLEEING` (goal speed 1.5); Enzo runs only while it has the MOVEMENT_SPEED potion (deep-dark / no-line-of-sight bonus applied in tick()).

Reasoning for state-based over a velocity threshold: the flee/speed states are server-authoritative, already synced by GeckoLib's EntityAnimDataSyncPacket, and avoid guessing an absolute block/tick cutoff that config multipliers and potion buffs would shift. Verified non-issues (do not re-investigate): GeckoLib `setAnimation()` skips restarts for equal RawAnimations, and animation state is synced server-to-client.

Verification: `./gradlew.bat build --no-daemon` -> BUILD SUCCESSFUL in 30s. Code commit follows; then push.

---

T6-04 [VERIFY] Headless verification of the animation feature. The user could not watch the game in person, so verification was done against the exact production decision code without a rendered Minecraft window (which an agent cannot see).

- Resource audit (`C:\Users\HP\AppData\Local\Temp\opencode\verify_anims.py`): all 37 Java-referenced `animation.*` names resolve in the 4 animation JSONs; all animation bone targets exist in the 4 geo models; all 10 newly wired animations are referenced. No missing names or bones.
- Production refactor: added `src/main/java/com/dwellers/mod/animation/DwellerAnimationChoice.java`, a pure class whose `enzo`/`kauan`/`francisco`/`bossAttackAnimation` helpers encode the exact controller branch order and return a `Choice(animation, loop)`. The three entity `registerControllers()` methods now read their state and delegate to these helpers before applying `RawAnimation.begin().then(...)`. This makes the decision logic testable with no world/entity instance.
- Added a `verification` source set and `verifyAnimations` JavaExec task in `build.gradle` (no JUnit engine is available, so the harness is plain Java with manual asserts). Harness: `src/verification/java/com/dwellers/mod/animation/AnimationVerification.java`, 43 assertions covering every Enzo/Kauan/Francisco controller branch and all 7 boss attack IDs (including new IDs 6 `boss_slam` / 7 `boss_shockwave`).
- Results: `./gradlew.bat verifyAnimations --no-daemon` -> `Animation decisions verified: 43 passed, 0 failed`, BUILD SUCCESSFUL in 26s. Full `./gradlew.bat build --no-daemon` -> BUILD SUCCESSFUL in 22s.

Honest scope note: this proves the controller logic selects the intended animation for each state and that all referenced assets exist. It does not render the game, so visual quality/timing feel is not something an agent can confirm; that still needs the user's eyes in a live game.
