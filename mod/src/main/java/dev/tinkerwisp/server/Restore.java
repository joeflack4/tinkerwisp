package dev.tinkerwisp.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Puts back what was there, only where the block is still the one the helper placed. */
final class Restore {
    private Restore() {
    }

    /** @return how many spots were left alone */
    static int restore(ServerLevel level, List<Change> changes) {
        Map<BlockPos, BlockState> restored = new HashMap<>();
        List<Change> done = new ArrayList<>();
        int skipped = 0;
        // Hanging things first, so they are gone before what holds them.
        for (int i = changes.size() - 1; i >= 0; i--) {
            Change change = changes.get(i);
            if (change.skipped) continue;
            BlockState now = level.getBlockState(change.pos);
            if (now == change.old) continue;
            if (!stillOurs(now, change.placed)) {
                skipped++;
                continue;
            }
            level.setBlock(change.pos, change.old, Placement.FLAGS);
            restored.put(change.pos, now);
            done.add(change);
        }
        skipped += keepSupports(level, restored);
        Placement.settle(level, done);
        liftPlayers(level);
        return skipped;
    }

    /** Ground coming back must not bury anyone: move them up to the first free spot. */
    private static void liftPlayers(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || level.noCollision(player)) continue;
            for (int up = 1; up <= 16; up++) {
                if (level.noCollision(player, player.getBoundingBox().move(0, up, 0))) {
                    player.teleportTo(player.getX(), player.getY() + up, player.getZ());
                    break;
                }
            }
        }
    }

    static boolean stillOurs(BlockState now, BlockState placed) {
        // The same block, whatever has happened to it since (a door opened, water levels changed).
        if (now.is(placed.getBlock())) return true;
        // Grass spreads and dies.
        if (soil(now) && soil(placed)) return true;
        // Snow or flowing water may have drifted into a spot that was cleared.
        return placed.isAir() && (now.is(Blocks.SNOW)
                || !now.getFluidState().isEmpty() && !now.getFluidState().isSource());
    }

    private static boolean soil(BlockState state) {
        return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK);
    }

    /**
     * If the player hung something of their own (a torch, a sign, a painting) on the helper's work,
     * keep the block that holds it.
     */
    private static int keepSupports(ServerLevel level, Map<BlockPos, BlockState> restored) {
        List<BlockPos> keep = new ArrayList<>();
        restored.forEach((pos, was) -> {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (restored.containsKey(next)) continue;
                BlockState state = level.getBlockState(next);
                if (!state.isAir() && !BlockRules.plant(state) && state.getFluidState().isEmpty()
                        && !state.canSurvive(level, next)) {
                    keep.add(pos);
                    return;
                }
            }
            if (!level.getEntitiesOfClass(HangingEntity.class, new AABB(pos).inflate(0.1), e -> !e.survives()).isEmpty()) {
                keep.add(pos);
            }
        });
        for (BlockPos pos : keep) level.setBlock(pos, restored.get(pos), Placement.FLAGS);
        return keep.size();
    }
}
