# AUTODEV Backlog — the-dwellers-mod 4hr Sprint

> Permanent task memory for the autonomous sprint. Read before picking work;
> mark `[x]` only after the change passes a full `gradlew.bat build` and is committed.
> If a change fails 3 fix attempts, revert with `git checkout -- .`, log the
> failure in AUTODEV_LOG.md, and move to the next task.

Branch: `autodev/4hr-sprint`
Baseline build: PASS (`BUILD SUCCESSFUL in 5m 17s`) on `main` state before edits.

## Tracks

- Track 1 — Stability & Crash Fixes
- Track 2 — AI & Gameplay Correctness
- Track 3 — Performance & Multiplayer Safety
- Track 4 — Configuration & Content Integrity
- Track 5 — Documentation, Command & Polish

---

## Track 1 — Stability & Crash Fixes

- [x] T1-01 [HIGH] Guard `HorrorDirector.getAdjustedCooldown()` (lines ~861-873) against zero/small ranges. `random.nextInt(range/4)`, `/3`, `/2` and `random.nextInt(range)` throw `IllegalArgumentException` when `range == max-min` is 0. Clamp `range = Math.max(1, max-min)` and divisors with `Math.max(1, ...)`.
- [x] T1-02 [HIGH] Fix boss advancement never awarded: `FranciscoDwellerEntity.getDeathSound()` (lines ~1364-1393) calls `setTarget(null)` at ~1372 BEFORE `getTarget() instanceof ServerPlayer` at ~1377, so `defeat_worldroot_colossus` never fires. Capture `LivingEntity victim = getTarget()` before clearing.
- [x] T1-03 [HIGH] Fix `HorrorDirector` static `INSTANCES` HashMap leak (line ~40): add `@SubscribeEvent` handler for `WorldEvent.Unload` (and `ServerStoppedEvent`) to remove the level and clear its sessions/signals.
- [x] T1-04 [MED] Enforce `min < max` in `ModConfig.validateConfig()` (defense in depth for T1-01); currently only swaps `min>max`, allowing `min==max`.
- [x] T1-05 [MED] Audit all `@Mod.EventBusSubscriber` / `@SubscribeEvent` registrations for correct bus and static handlers; fix any that would silently never fire.

---

## Track 2 — AI & Gameplay Correctness

- [x] T2-01 [HIGH] Fix `BossGoal` recovery bug: `selectedAttack = -1` at line ~122 happens before `if (selectedAttack != AT_MELEE_COMBO)` at ~125, so recoveryTicks is ALWAYS set. Capture `boolean wasHeavy` before resetting.
- [x] T2-02 [MED] Remove dead self-assignment `setTarget(getTarget());` in `FranciscoDwellerEntity.startTransform()` (line ~223).
- [x] T2-03 [MED] Move `ambushCooldown` decrement out of `AmbushGoal.canUse()` predicate (lines ~44-47) into `tick()`; predicates are called repeatedly and cause side effects.
- [x] T2-04 [LOW] Remove unused `distracted` local in `AmbushGoal` (~line 80) if confirmed unused.
- [x] T2-05 [MED] Resolve `StalkerGoal` DISAPPEARED dead code: `doDisappear()` calls `entity.discard()` so `handleDisappeared()` / `findReappear()` are unreachable. Pick canonical behavior; remove dead code OR implement proper vanish/reappear (invisible + timer).
- [x] T2-06 [LOW] Remove unused private fields/imports in `FranciscoDwellerEntity` (`musicTick`, `emergencyComboStep`, `emergencyComboTimer`) after grep verification.
- [x] T2-07 [MED] Guard `BreakBlockGoal` against unbreakable blocks: skip when `state.getDestroySpeed(level, pos) < 0` (bedrock) in addition to tag blacklist.
- [x] T2-08 [MED] Verify `FranciscoDwellerEntity.die()` (line ~1396) advancement loop ordering relative to `super.die()`; award before entity is removed if needed.

---

## Track 3 — Performance & Multiplayer Safety

- [x] T3-01 [MED] Fix `PlayerSession` cache refresh interval: `updatePlayerSessions()` calls `updateCache()` every 10 ticks but counter yields ~600 ticks while comment says 60. Make interval match intent.
- [x] T3-02 [MED] Optimize `HorrorDirector.countNearbyCampfires()` (lines ~509-520) scanning 21*21*5=2205 states per refresh; reduce radius / early-out.
- [x] T3-03 [MED] Optimize `PlayerSession.refreshCache()` (lines ~1096-1115) scanning 17*17*5=1445 states; consider combining passes.
- [x] T3-04 [MED] Audit client/server safety of entity tick/render paths; ensure no `ServerLevel` casts or particle/sound sends on client side (Kauan/Enzo early-return, Francisco `instanceof ServerLevel` checks).
- [x] T3-05 [MED] Prune dead/disconnected players in `updatePlayerSessions()` (lines ~383-397) before `computeIfAbsent`.
- [x] T3-06 [LOW] Remove redundant `level.isClientSide` return and `(ServerLevel)` cast in `triggerDynamicEvent()` (lines ~199-200).

---

## Track 4 — Configuration & Content Integrity

- [x] T4-01 [MED] Expose stalk duration as a config value with default + comment, read via `ModConfig` (keep centralized pattern).
- [x] T4-02 [MED] Expose health/attack/speed multipliers config for dwellers with sensible defaults + comments.
- [x] T4-03 [MED] Audit `assets/the_dwellers/sounds.json` keys against `ModSounds` registrations and actual `.ogg` files; fix mismatches.
- [x] T4-04 [MED] Audit `lang/en_us.json` vs `lang/pt_br.json` for key parity; add missing translations.
- [x] T4-05 [MED] Audit item registrations vs lang keys + item models (`models/item/*.json`); fix missing entries.
- [x] T4-06 [LOW] Verify data integrity: loot tables, recipes, advancements reference valid items/entities; fix broken references.
- [x] T4-07 [HIGH] Boss encounter/witness advancements use `minecraft:impossible` triggers and are never awarded by code, so the whole boss chain (witness -> break core -> defeat/survive) is unreachable. Award `encounter_francisco` on first sighting and `witness_francisco_boss` on sighting/transform via a shared helper.

---

## Track 5 — Documentation, Command & Polish

- [x] T5-01 [MED] Update README.md with configuration section documenting all config options and defaults.
- [x] T5-02 [MED] Audit `DwellerCommand` permission levels, argument handling, and feedback messages; fix issues.
- [x] T5-03 [MED] Audit `ClientModEvents` for client-only safety (no server casts, correct render registration).
- [x] T5-04 [LOW] Final TODO/FIXME/System.out/printStackTrace scan; remove any debug leftovers.
- [x] T5-05 [LOW] Final full `gradlew.bat build` verification and working-tree cleanliness check.
- [x] T5-09 [MED] `accessibility.reduced_boss_music` is declared but never read in Java, so the option does nothing. Honor it in `FranciscoDwellerEntity.handleBossMusic()` by stopping any started music and skipping playback.
- [x] T5-10 [MED] `min_group` / `max_group` per dweller are declared but never read, so director events always spawn exactly one mob. Spawn a group sized from those config values, capped by `max_simultaneous_dwellers` so defaults keep current behavior.
- [x] T5-07 [CRITICAL] HorrorDirector.doActualSpawn() creates the mob with `entityType.create(level)` but never calls `level.addFreshEntity(entity)`, so the director never actually spawns any dweller. Add the entity to the world after positioning/targeting.
- [x] T5-08 [MED] HorrorDirector.selectDweller() keeps zero-weight candidates; when all spawn weights are 0, `random.nextInt(Math.max(1, totalWeight))` yields 0 and the fall-through still spawns the last candidate. Filter non-positive weights and return null when none remain.
- [x] T5-06 [MED] Config multipliers are read inside static `createAttributes()` (shared `AttributeSupplier` built at registration), so `health/damage/speed_multiplier` may not take effect and cannot react to config changes. Apply multipliers per entity at construction and update Francisco's runtime `setBaseValue()` literals so they persist.
- [x] T5-11 [MED] Block breaking ignores the vanilla `mobGriefing` gamerule. Guard `BreakBlockGoal` and all of Francisco's direct `destroyBlock` paths (boss blocks, cone, foliage, forest chase, entrance, torch extinguish) with `GameRules.RULE_MOBGRIEFING`.
- [x] T5-12 [LOW] `SonarItem.java` is a complete right-click dweller-reveal item but is never registered (no item, lang keys, model or recipe). Register it so the content is actually obtainable. (CLOSED AS INVALID: no such class exists in the repo — false-positive audit finding, no code change needed.)
- [x] T5-13 [LOW] `sounds.json` defines 61 sound events but none declares a `volume`, so distant ambience is mixed at full strength. Add conservative per-sound volume values for distant/ambient cues while preserving subtitle keys and all registrations.
- [x] T6-01 [FEATURE] Wire the 10 authored-but-unused animations into the entity controllers: Enzo `run`/`rage`/`retreat`, Kauan `run`/`rage`/`being_watched_frozen`, Francisco `attack`/`destructive_slam` and boss `boss_slam`/`boss_shockwave`. Use `getLimbSwingAmount()` for run speed, `ambushPhase == RETREAT` for Enzo retreat, low-health-with-target for Enzo rage, `StalkPhase.FROZEN`/`RAGE` for Kauan, and early-boss vs final-rage variants for the boss slam/shockwave. No new art assets needed.
- [x] T6-02 [HIGH] Kauan `StalkPhase.RAGE` is never assigned anywhere (StalkerGoal only sets HIDDEN/STALKING/FROZEN/DISAPPEARED/CLOSE/TORMENT/FLEEING; Kauan.tick sets FLEEING/FROZEN/STALKING/DISAPPEARED), so `isRaging()` is always false and the newly wired rage animation is unreachable. Wire a real wounded-hunting condition in Kauan.tick() (health < 30% with a target, not while fleeing/disappeared), restoring to STALKING when healed.
- [x] T6-03 [HIGH] `state.getLimbSwingAmount() > 0.5f` cannot distinguish a walk from a run: GeckoLib passes `walkAnimation.speed`, which vanilla saturates at 1.0 for any movement >= 0.25 blocks/tick, so the new `run` animations play for all movement and `walk` is unreachable. Use state-based signals instead: Kauan `stalkPhase == FLEEING`, Enzo `hasEffect(MOVEMENT_SPEED)` (deep-dark / no-LOS bonus).
- [x] T6-04 [VERIFY] Verify the animation feature headlessly (user cannot watch the game in person). Extract the three controllers' animation decisions into a pure `DwellerAnimationChoice` helper and assert every branch with a plain-Java harness run via a `verifyAnimations` Gradle task; audit that all referenced animation names and bone targets resolve in the resource files.

---

## Notes

- Build command: `cd C:\Users\HP\Documents\the-dwellers-mod; .\gradlew.bat build`
- NOTE: exit code 1 from PowerShell is a stderr-as-error artifact; rely on `BUILD SUCCESSFUL` text.
- Commit convention: `fix:`, `feat:`, `perf:`, `refactor:`, `chore:`, `docs:`.
- After every commit: mark task `[x]` here + append entry to AUTODEV_LOG.md.
