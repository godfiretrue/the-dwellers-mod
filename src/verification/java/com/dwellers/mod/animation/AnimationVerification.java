package com.dwellers.mod.animation;

import com.dwellers.mod.animation.DwellerAnimationChoice.Choice;
import software.bernie.geckolib.core.animation.Animation;

import java.util.ArrayList;
import java.util.List;

/**
 * Headless verification of the exact animation decisions the dweller
 * controllers make. No Minecraft world, no rendered window: this calls the
 * same pure helper methods the production controllers call, so a wrong branch
 * order or a missing animation name fails here without launching the game.
 *
 * <p>Run with {@code ./gradlew.bat verifyAnimations}.
 */
public final class AnimationVerification {
    private static int passed = 0;
    private static final List<String> failures = new ArrayList<>();

    private static final Animation.LoopType LOOP = Animation.LoopType.LOOP;
    private static final Animation.LoopType ONCE = Animation.LoopType.PLAY_ONCE;

    private static void check(String label, Choice actual, String expectedAnim, Animation.LoopType expectedLoop) {
        if (actual.animation().equals(expectedAnim) && actual.loop() == expectedLoop) {
            passed++;
        } else {
            failures.add(label + " -> expected " + expectedAnim + "/" + expectedLoop
                    + " but got " + actual.animation() + "/" + actual.loop());
        }
    }

    public static void main(String[] args) {
        // ---- Enzo ----
        check("enzo retreat",
                DwellerAnimationChoice.enzo(DwellerAnimationChoice.ENZO_RETREAT, false, 0, false, false, true, false, true),
                "animation.enzo_dweller.retreat", LOOP);
        check("enzo attacked",
                DwellerAnimationChoice.enzo(0, true, 0, false, false, false, false, true),
                "animation.enzo_dweller.disappear", LOOP);
        check("enzo fleeing",
                DwellerAnimationChoice.enzo(DwellerAnimationChoice.ENZO_FLEEING, false, 0, false, false, true, false, true),
                "animation.enzo_dweller.disappear", LOOP);
        check("enzo big tremble",
                DwellerAnimationChoice.enzo(0, false, 12, false, false, false, false, true),
                "animation.enzo_dweller.ambush_lunge", LOOP);
        check("enzo ready",
                DwellerAnimationChoice.enzo(DwellerAnimationChoice.ENZO_READY, false, 0, false, false, false, false, true),
                "animation.enzo_dweller.ambush_lunge", LOOP);
        check("enzo small tremble",
                DwellerAnimationChoice.enzo(0, false, 3, false, false, false, false, true),
                "animation.enzo_dweller.ambush_lunge", LOOP);
        check("enzo swing",
                DwellerAnimationChoice.enzo(0, false, 0, true, false, false, false, true),
                "animation.enzo_dweller.attack", ONCE);
        check("enzo wounded hunting",
                DwellerAnimationChoice.enzo(0, false, 0, false, true, false, false, true),
                "animation.enzo_dweller.rage", LOOP);
        check("enzo running (speed potion)",
                DwellerAnimationChoice.enzo(0, false, 0, false, false, true, true, true),
                "animation.enzo_dweller.run", LOOP);
        check("enzo stalking while moving",
                DwellerAnimationChoice.enzo(0, false, 0, false, false, true, false, true),
                "animation.enzo_dweller.stalk", LOOP);
        check("enzo walking while moving, no target",
                DwellerAnimationChoice.enzo(0, false, 0, false, false, true, false, false),
                "animation.enzo_dweller.walk", LOOP);
        check("enzo idle with target after attack",
                DwellerAnimationChoice.enzo(0, true, 0, false, false, false, false, true),
                "animation.enzo_dweller.disappear", LOOP);
        check("enzo idle",
                DwellerAnimationChoice.enzo(0, false, 0, false, false, false, false, false),
                "animation.enzo_dweller.idle", LOOP);

        // ---- Kauan ----
        check("kauan invisible",
                DwellerAnimationChoice.kauan(true, 0, false, false, false),
                "animation.kauan_dweller.disappear", LOOP);
        check("kauan disappeared phase",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_DISAPPEARED, false, false, false),
                "animation.kauan_dweller.disappear", LOOP);
        check("kauan frozen",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_FROZEN, false, false, true),
                "animation.kauan_dweller.being_watched_frozen", LOOP);
        check("kauan rage",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_RAGE, false, false, true),
                "animation.kauan_dweller.rage", LOOP);
        check("kauan swing",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_STALKING, true, false, true),
                "animation.kauan_dweller.attack", ONCE);
        check("kauan running while fleeing",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_FLEEING, false, true, true),
                "animation.kauan_dweller.run", LOOP);
        check("kauan walking while moving, not fleeing",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_STALKING, false, true, true),
                "animation.kauan_dweller.walk", LOOP);
        check("kauan stalking",
                DwellerAnimationChoice.kauan(false, DwellerAnimationChoice.KAUAN_STALKING, false, false, true),
                "animation.kauan_dweller.stalk", LOOP);
        check("kauan idle",
                DwellerAnimationChoice.kauan(false, 0, false, false, false),
                "animation.kauan_dweller.idle", LOOP);

        // ---- Francisco boss attack id mapping ----
        check("boss attack 1", boss(1), "animation.francisco_dweller_boss.boss_melee_combo", ONCE);
        check("boss attack 2", boss(2), "animation.francisco_dweller_boss.boss_double_slam", ONCE);
        check("boss attack 3", boss(3), "animation.francisco_dweller_boss.boss_stomp_shockwave", ONCE);
        check("boss attack 4", boss(4), "animation.francisco_dweller_boss.boss_roar", ONCE);
        check("boss attack 5", boss(5), "animation.francisco_dweller_boss.boss_root_cage", ONCE);
        check("boss attack 6 (new boss_slam)", boss(6), "animation.francisco_dweller_boss.boss_slam", ONCE);
        check("boss attack 7 (new boss_shockwave)", boss(7), "animation.francisco_dweller_boss.boss_shockwave", ONCE);

        // ---- Francisco boss states ----
        check("boss dead",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_DEAD, 0, 0, false, false, false, false),
                "animation.francisco_dweller_boss.boss_death", ONCE);
        check("boss transforming",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_TRANSFORMING, 0, 0, false, false, false, false),
                "animation.francisco_dweller_boss.boss_transform", ONCE);
        check("final rage idle",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_FINAL_RAGE, 0, 0, false, false, false, true),
                "animation.francisco_dweller_boss.boss_final_rage", LOOP);
        check("final rage moving",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_FINAL_RAGE, 0, 0, false, false, true, true),
                "animation.francisco_dweller_boss.boss_walk", LOOP);
        check("boss idle",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_BOSS, 0, 0, false, false, false, false),
                "animation.francisco_dweller_boss.boss_idle", LOOP);
        check("boss combat idle",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_BOSS, 0, 0, false, false, false, true),
                "animation.francisco_dweller_boss.boss_combat_idle", LOOP);
        check("boss moving",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_BOSS, 0, 0, false, false, true, true),
                "animation.francisco_dweller_boss.boss_walk", LOOP);

        // ---- Francisco normal ----
        check("francisco destructive slam",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 20, false, false, false, true),
                "animation.francisco_dweller.destructive_slam", ONCE);
        check("francisco attack",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 0, true, false, false, true),
                "animation.francisco_dweller.attack", ONCE);
        check("francisco raging",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 0, false, true, false, true),
                "animation.francisco_dweller.rage", LOOP);
        check("francisco run",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 0, false, false, true, true),
                "animation.francisco_dweller.run", LOOP);
        check("francisco walk",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 0, false, false, true, false),
                "animation.francisco_dweller.walk", LOOP);
        check("francisco stalk",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 0, false, false, false, true),
                "animation.francisco_dweller.stalk", LOOP);
        check("francisco idle",
                DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_NORMAL, 0, 0, false, false, false, false),
                "animation.francisco_dweller.idle", LOOP);

        System.out.println("Animation decisions verified: " + passed + " passed, " + failures.size() + " failed");
        for (String failure : failures) {
            System.out.println("  FAIL: " + failure);
        }
        if (!failures.isEmpty()) {
            System.exit(1);
        }
    }

    private static Choice boss(int attackId) {
        return DwellerAnimationChoice.francisco(DwellerAnimationChoice.BOSS_BOSS, attackId, 0, false, false, false, true);
    }
}
