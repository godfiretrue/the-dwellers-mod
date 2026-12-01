package com.dwellers.mod.entity.ai;

import com.dwellers.mod.config.ModConfig;
import com.dwellers.mod.entity.FranciscoDwellerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

public class BreakBlockGoal extends Goal {
    private final FranciscoDwellerEntity entity;
    private int breakCooldown = 20;
    private int rageTimer = 0;
    private static final int RAGE_THRESHOLD = 80;
    private static final int PULSE_INTERVAL = 15;

    public BreakBlockGoal(FranciscoDwellerEntity entity) {
        this.entity = entity;
    }

    @Override
    public boolean canUse() {
        // The vanilla gamerule is the server operator's final say on block damage,
        // even when the mod's own griefing config is enabled.
        if (!entity.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return false;
        return entity.getTarget() != null && entity.distanceTo(entity.getTarget()) < 30;
    }

    @Override
    public void start() {
        rageTimer = 0;
        breakCooldown = PULSE_INTERVAL;
    }

    @Override
    public void tick() {
        if (entity.getTarget() == null) return;
        if (!ModConfig.ALLOW_GRIEFING.get()) return;

        LivingEntity target = entity.getTarget();
        double dist = entity.distanceTo(target);
        Level level = entity.level();

        if (dist > 6) rageTimer++;
        else rageTimer = Math.max(0, rageTimer - 2);

        entity.setRaging(rageTimer > RAGE_THRESHOLD);

        if (breakCooldown > 0) { breakCooldown--; return; }

        AABB destroyBox = entity.getBoundingBox().inflate(2.5, 1.5, 2.5);
        List<BlockPos> toBreak = new ArrayList<>();

        for (int x = (int) destroyBox.minX; x <= destroyBox.maxX; x++)
            for (int y = (int) destroyBox.minY; y <= destroyBox.maxY; y++)
                for (int z = (int) destroyBox.minZ; z <= destroyBox.maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || state.liquid() || ModConfig.isBlockBlacklisted(state.getBlock())) continue;
                    // Bedrock, barriers and other unbreakable blocks report a
                    // negative destroy speed; never try to break them.
                    if (state.getDestroySpeed(level, pos) < 0) continue;

                    boolean shouldBreak = state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) ||
                            state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_FENCES) ||
                            state.is(BlockTags.DOORS) || state.is(BlockTags.FENCE_GATES) ||
                            state.is(BlockTags.WALLS) || state.is(BlockTags.FENCES);

                    if (entity.isRaging() && !shouldBreak) {
                        shouldBreak = state.getDestroySpeed(level, pos) < 4.0f;
                    }

                    if (shouldBreak) toBreak.add(pos);
                }

        if (!toBreak.isEmpty()) {
            BlockPos targetPos = toBreak.get(level.random.nextInt(toBreak.size()));
            // Capture the state before breaking: after destroyBlock it is air,
            // which would produce the wrong (invisible) block particles.
            BlockState bs = level.getBlockState(targetPos);
            level.destroyBlock(targetPos, true, entity);
            if (level instanceof ServerLevel server) {
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bs),
                        targetPos.getX() + 0.5, targetPos.getY() + 0.5, targetPos.getZ() + 0.5,
                        6, 0.3, 0.3, 0.3, 0.05);
            }
        }

        breakCooldown = entity.isRaging() ? PULSE_INTERVAL / 2 : PULSE_INTERVAL;
    }
}
