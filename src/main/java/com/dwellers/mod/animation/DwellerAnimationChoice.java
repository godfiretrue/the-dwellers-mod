package com.dwellers.mod.animation;

import software.bernie.geckolib.core.animation.Animation;

/**
 * Pure, side-effect-free animation decisions shared by the dweller animation
 * controllers and the headless verification harness.
 *
 * <p>The controllers pass their current state in as plain values and apply the
 * returned {@link Choice}. Keeping the branch order here means the same code
 * runs in the game and in tests, so a headless harness can prove which pose a
 * given state selects without a rendered window or a live world.
 */
public final class DwellerAnimationChoice {
    private DwellerAnimationChoice() {}

    public record Choice(String animation, Animation.LoopType loop) {}

    private static Choice loop(String animation) {
        return new Choice(animation, Animation.LoopType.LOOP);
    }

    private static Choice once(String animation) {
        return new Choice(animation, Animation.LoopType.PLAY_ONCE);
    }

    /** AmbushPhase ordinals: STALKING, CIRCLING, HIDING, SETUP, READY, ATTACKING, FLEEING, RETREAT. */
    public static final int ENZO_RETREAT = 7;
    public static final int ENZO_FLEEING = 6;
    public static final int ENZO_READY = 4;

    public static Choice enzo(int ambushPhase, boolean hasAttacked, int headTrembleTimer,
                              boolean swinging, boolean woundedHunting, boolean moving,
                              boolean speedBoosted, boolean hasTarget) {
        if (ambushPhase == ENZO_RETREAT) {
            return loop("animation.enzo_dweller.retreat");
        }
        if (hasAttacked || ambushPhase == ENZO_FLEEING) {
            return loop("animation.enzo_dweller.disappear");
        }
        if (headTrembleTimer > 8) {
            return loop("animation.enzo_dweller.ambush_lunge");
        }
        if (ambushPhase == ENZO_READY || headTrembleTimer > 0) {
            return loop("animation.enzo_dweller.ambush_lunge");
        }
        if (swinging) {
            return once("animation.enzo_dweller.attack");
        }
        if (woundedHunting) {
            return loop("animation.enzo_dweller.rage");
        }
        if (moving) {
            if (speedBoosted) {
                return loop("animation.enzo_dweller.run");
            }
            return loop(hasTarget ? "animation.enzo_dweller.stalk" : "animation.enzo_dweller.walk");
        }
        if (hasTarget && !hasAttacked) {
            return loop("animation.enzo_dweller.disappear");
        }
        return loop("animation.enzo_dweller.idle");
    }

    /** StalkPhase ordinals: HIDDEN, STALKING, CLOSE, TORMENT, FROZEN, RAGE, FLEEING, DISAPPEARED. */
    public static final int KAUAN_STALKING = 1;
    public static final int KAUAN_FROZEN = 4;
    public static final int KAUAN_RAGE = 5;
    public static final int KAUAN_FLEEING = 6;
    public static final int KAUAN_DISAPPEARED = 7;

    public static Choice kauan(boolean invisible, int stalkPhase, boolean swinging,
                               boolean moving, boolean hasTarget) {
        if (invisible || stalkPhase == KAUAN_DISAPPEARED) {
            return loop("animation.kauan_dweller.disappear");
        }
        if (stalkPhase == KAUAN_FROZEN) {
            return loop("animation.kauan_dweller.being_watched_frozen");
        }
        if (stalkPhase == KAUAN_RAGE) {
            return loop("animation.kauan_dweller.rage");
        }
        if (swinging) {
            return once("animation.kauan_dweller.attack");
        }
        if (moving) {
            return loop(stalkPhase == KAUAN_FLEEING
                    ? "animation.kauan_dweller.run"
                    : "animation.kauan_dweller.walk");
        }
        if (hasTarget && stalkPhase == KAUAN_STALKING) {
            return loop("animation.kauan_dweller.stalk");
        }
        return loop("animation.kauan_dweller.idle");
    }

    /** BossState ordinals: NORMAL, TRANSFORMING, BOSS, FINAL_RAGE, DEAD. */
    public static final int BOSS_NORMAL = 0;
    public static final int BOSS_TRANSFORMING = 1;
    public static final int BOSS_BOSS = 2;
    public static final int BOSS_FINAL_RAGE = 3;
    public static final int BOSS_DEAD = 4;

    public static String bossAttackAnimation(int id) {
        return switch (id) {
            case 1 -> "animation.francisco_dweller_boss.boss_melee_combo";
            case 2 -> "animation.francisco_dweller_boss.boss_double_slam";
            case 3 -> "animation.francisco_dweller_boss.boss_stomp_shockwave";
            case 4 -> "animation.francisco_dweller_boss.boss_roar";
            case 5 -> "animation.francisco_dweller_boss.boss_root_cage";
            case 6 -> "animation.francisco_dweller_boss.boss_slam";
            case 7 -> "animation.francisco_dweller_boss.boss_shockwave";
            default -> null;
        };
    }

    public static Choice francisco(int bossState, int bossAttackId, int destructiveSlamTicks,
                                   boolean swinging, boolean raging, boolean moving, boolean hasTarget) {
        if (bossState == BOSS_DEAD) {
            return once("animation.francisco_dweller_boss.boss_death");
        }
        if (bossState == BOSS_TRANSFORMING) {
            return once("animation.francisco_dweller_boss.boss_transform");
        }
        String bossAttack = bossAttackAnimation(bossAttackId);
        if (bossAttack != null) {
            return once(bossAttack);
        }
        if (bossState == BOSS_FINAL_RAGE) {
            return loop(moving
                    ? "animation.francisco_dweller_boss.boss_walk"
                    : "animation.francisco_dweller_boss.boss_final_rage");
        }
        if (bossState == BOSS_BOSS) {
            if (moving) {
                return loop("animation.francisco_dweller_boss.boss_walk");
            }
            return loop(hasTarget
                    ? "animation.francisco_dweller_boss.boss_combat_idle"
                    : "animation.francisco_dweller_boss.boss_idle");
        }
        if (destructiveSlamTicks > 0) {
            return once("animation.francisco_dweller.destructive_slam");
        }
        if (swinging) {
            return once("animation.francisco_dweller.attack");
        }
        if (raging) {
            return loop("animation.francisco_dweller.rage");
        }
        if (moving) {
            return loop(hasTarget
                    ? "animation.francisco_dweller.run"
                    : "animation.francisco_dweller.walk");
        }
        if (hasTarget) {
            return loop("animation.francisco_dweller.stalk");
        }
        return loop("animation.francisco_dweller.idle");
    }
}
