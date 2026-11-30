package com.dwellers.mod.entity.ai;

import com.dwellers.mod.entity.FranciscoDwellerEntity;
import com.dwellers.mod.entity.FranciscoDwellerEntity.BossState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;

public class BossGoal extends Goal {
    private final FranciscoDwellerEntity boss;

    // Attack IDs
    private static final int AT_MELEE_COMBO = 0;
    private static final int AT_GROUND_SLAM = 1;
    private static final int AT_SHOCKWAVE = 2;
    private static final int AT_ROOT_CAGE = 3;
    private static final int AT_FALLING_DEBRIS = 4;
    private static final int AT_BOSS_ROAR = 5;

    // Cooldown groups (ticks) — Dark Souls pace: frequent but punishable
    private static final int CD_MINOR_BASE = 20;
    private static final int CD_MAJOR_BASE = 60;
    private static final int CD_ROAR_BASE = 200;
    private static final int CD_DESTRUCTION_BASE = 100;

    // Recovery window after heavy attacks (player punish window)
    private static final int RECOVERY_TICKS = 15;

    private int minorCd = 0;
    private int majorCd = 0;
    private int roarCd = 0;
    private int destructionCd = 0;
    private int recoveryTicks = 0;
    private int selectedAttack = -1;
    private int lastAttack = -1;
    private int approachTimer = 0;
    private int emergencyComboStep = -1;
    private int emergencyComboTimer = 0;
    private boolean approachPhase = true;

    public BossGoal(FranciscoDwellerEntity boss) {
        this.boss = boss;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        return boss.isBossForm() && boss.getTarget() != null && boss.canBossAttack();
    }

    @Override
    public boolean canContinueToUse() {
        return boss.isBossForm() && boss.getTarget() != null && boss.getTarget().isAlive();
    }

    @Override
    public void start() {
        selectAttack();
    }

    @Override
    public void tick() {
        if (minorCd > 0) minorCd--;
        if (majorCd > 0) majorCd--;
        if (roarCd > 0) roarCd--;
        if (destructionCd > 0) destructionCd--;
        if (recoveryTicks > 0) recoveryTicks--;

        LivingEntity target = boss.getTarget();
        if (target == null) return;

        double dist = boss.distanceTo(target);
        boolean finalRage = boss.getBossState() == BossState.FINAL_RAGE;
        double speed = finalRage ? 0.4 : 0.32;

        boss.getLookControl().setLookAt(target, 30.0f, 30.0f);

        // Emergency combo during final rage
        if (emergencyComboStep >= 0) {
            if (emergencyComboTimer > 0) {
                emergencyComboTimer--;
                boss.getNavigation().stop();
                return;
            }
            executeComboStep(target, dist);
            return;
        }

        // Recovery pause after heavy attack
        if (recoveryTicks > 0) {
            boss.getNavigation().stop();
            return;
        }

        // Approach phase: move into range with timeout
        if (approachPhase) {
            double neededRange = getApproachRange(selectedAttack);
            if (dist > neededRange) {
                approachTimer++;
                if (approachTimer > 100) {
                    // Can't reach target, try a ranged attack instead
                    approachTimer = 0;
                    selectedAttack = -1;
                    selectAttack();
                    return;
                }
                boss.getNavigation().moveTo(target, speed);
                return;
            }
            boss.getNavigation().stop();
            approachPhase = false;
            approachTimer = 0;
            return;
        }

        // Execute selected attack
        if (selectedAttack >= 0) {
            // Keep the executed attack in a local: selectedAttack is cleared
            // below before the recovery check, which previously made this
            // condition always true and gave the boss recovery after every hit.
            int executed = selectedAttack;
            executeAttack(executed, target, dist);
            lastAttack = executed;
            selectedAttack = -1;
            approachPhase = true;
            // After heavy attacks, enter recovery
            if (executed != AT_MELEE_COMBO) {
                recoveryTicks = RECOVERY_TICKS;
            }
            selectAttack();
        }
    }

    private double getApproachRange(int attack) {
        return switch (attack) {
            case AT_MELEE_COMBO -> 5.0;
            case AT_GROUND_SLAM -> 7.0;
            case AT_SHOCKWAVE -> 8.0;
            case AT_ROOT_CAGE -> 14.0;
            case AT_FALLING_DEBRIS -> 18.0;
            case AT_BOSS_ROAR -> 12.0;
            default -> 10.0;
        };
    }

    private void executeAttack(int attack, LivingEntity target, double dist) {
        switch (attack) {
            case AT_MELEE_COMBO -> {
                boss.doBossMeleeCombo();
                minorCd = CD_MINOR_BASE + boss.getRandom().nextInt(20);
            }
            case AT_GROUND_SLAM -> {
                boss.doBossGroundSlam();
                majorCd = CD_MAJOR_BASE + boss.getRandom().nextInt(80);
            }
            case AT_SHOCKWAVE -> {
                boss.doBossShockwave();
                majorCd = CD_MAJOR_BASE + boss.getRandom().nextInt(60);
            }
            case AT_ROOT_CAGE -> {
                boss.doBossRootCage();
                majorCd = CD_MAJOR_BASE + boss.getRandom().nextInt(100);
            }
            case AT_FALLING_DEBRIS -> {
                boss.doBossFallingDebris();
                destructionCd = CD_DESTRUCTION_BASE + boss.getRandom().nextInt(100);
            }
            case AT_BOSS_ROAR -> {
                boss.doBossRoar();
                roarCd = CD_ROAR_BASE + boss.getRandom().nextInt(200);
            }
        }
    }

    private void selectAttack() {
        if (!boss.canBossAttack()) return;

        LivingEntity target = boss.getTarget();
        if (target == null) return;

        approachTimer = 0;
        double dist = boss.distanceTo(target);
        boolean finalRage = boss.getBossState() == BossState.FINAL_RAGE;

        // Final rage emergency combo trigger (only if target is in range)
        if (finalRage && emergencyComboStep < 0 && dist < 15 && boss.getRandom().nextInt(8) == 0) {
            startEmergencyCombo();
            return;
        }

        // Build available pool based on distance and cooldowns
        // Close (0-7): melee combo, ground slam, shockwave
        // Medium (7-15): root cage, shockwave, roar
        // Far (15+): falling debris, root cage
        // Final rage: all attacks cooldown faster

        int[] candidates;
        int totalWeight = 0;
        int[] weights;

        if (dist < 7) {
            int candidatesCount = 0;
            int[] temp = new int[6];
            int[] tempW = new int[6];
            if (minorCd <= 0) { temp[candidatesCount] = AT_MELEE_COMBO; tempW[candidatesCount] = 40; candidatesCount++; }
            if (majorCd <= 0) { temp[candidatesCount] = AT_GROUND_SLAM; tempW[candidatesCount] = 30; candidatesCount++; }
            if (majorCd <= 0) { temp[candidatesCount] = AT_SHOCKWAVE; tempW[candidatesCount] = 20; candidatesCount++; }
            if (roarCd <= 0) { temp[candidatesCount] = AT_BOSS_ROAR; tempW[candidatesCount] = 10; candidatesCount++; }
            candidates = new int[candidatesCount];
            weights = new int[candidatesCount];
            System.arraycopy(temp, 0, candidates, 0, candidatesCount);
            System.arraycopy(tempW, 0, weights, 0, candidatesCount);
        } else if (dist < 15) {
            int candidatesCount = 0;
            int[] temp = new int[6];
            int[] tempW = new int[6];
            if (minorCd <= 0) { temp[candidatesCount] = AT_MELEE_COMBO; tempW[candidatesCount] = 15; candidatesCount++; }
            if (majorCd <= 0) { temp[candidatesCount] = AT_SHOCKWAVE; tempW[candidatesCount] = 25; candidatesCount++; }
            if (majorCd <= 0) { temp[candidatesCount] = AT_ROOT_CAGE; tempW[candidatesCount] = 25; candidatesCount++; }
            if (roarCd <= 0) { temp[candidatesCount] = AT_BOSS_ROAR; tempW[candidatesCount] = 20; candidatesCount++; }
            if (destructionCd <= 0) { temp[candidatesCount] = AT_FALLING_DEBRIS; tempW[candidatesCount] = 15; candidatesCount++; }
            candidates = new int[candidatesCount];
            weights = new int[candidatesCount];
            System.arraycopy(temp, 0, candidates, 0, candidatesCount);
            System.arraycopy(tempW, 0, weights, 0, candidatesCount);
        } else {
            int candidatesCount = 0;
            int[] temp = new int[6];
            int[] tempW = new int[6];
            if (destructionCd <= 0) { temp[candidatesCount] = AT_FALLING_DEBRIS; tempW[candidatesCount] = 45; candidatesCount++; }
            if (majorCd <= 0) { temp[candidatesCount] = AT_ROOT_CAGE; tempW[candidatesCount] = 30; candidatesCount++; }
            if (roarCd <= 0) { temp[candidatesCount] = AT_BOSS_ROAR; tempW[candidatesCount] = 15; candidatesCount++; }
            if (minorCd <= 0) { temp[candidatesCount] = AT_MELEE_COMBO; tempW[candidatesCount] = 10; candidatesCount++; }
            candidates = new int[candidatesCount];
            weights = new int[candidatesCount];
            System.arraycopy(temp, 0, candidates, 0, candidatesCount);
            System.arraycopy(tempW, 0, weights, 0, candidatesCount);
        }

        if (candidates.length == 0) {
            selectedAttack = -1;
            return;
        }

        // Penalize last attack to avoid repeating more than twice
        for (int i = 0; i < candidates.length; i++) {
            if (candidates[i] == lastAttack) {
                weights[i] /= 3;
            }
        }

        // Weighted random selection
        for (int w : weights) totalWeight += w;
        if (totalWeight <= 0) {
            selectedAttack = candidates[0];
            return;
        }

        int roll = boss.getRandom().nextInt(totalWeight);
        int cumulative = 0;
        selectedAttack = candidates[0];
        for (int i = 0; i < candidates.length; i++) {
            cumulative += weights[i];
            if (roll < cumulative) {
                selectedAttack = candidates[i];
                break;
            }
        }
    }

    private void startEmergencyCombo() {
        emergencyComboStep = 0;
        emergencyComboTimer = 10;
    }

    private void executeComboStep(LivingEntity target, double dist) {
        switch (emergencyComboStep) {
            case 0 -> {
                boss.doBossRoar();
                emergencyComboStep = 1;
                emergencyComboTimer = 60;
            }
            case 1 -> {
                boss.doBossShockwave();
                emergencyComboStep = 2;
                emergencyComboTimer = 50;
            }
            case 2 -> {
                boss.doBossGroundSlam();
                emergencyComboStep = -1;
                emergencyComboTimer = 0;
                recoveryTicks = RECOVERY_TICKS * 2;
                roarCd = CD_ROAR_BASE;
                majorCd = CD_MAJOR_BASE;
                minorCd = CD_MINOR_BASE;
            }
        }
    }
}
