package dev.tinkerwisp.server;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A build (or flatten, or lighting) being placed over several ticks. */
final class Placement {
    static final int PER_TICK = 300;
    /** Tell clients, but no neighbour updates and no drops until everything is in place. */
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    final UUID owner;
    final ServerLevel level;
    final List<Change> changes;
    final Set<BlockPos> positions = new HashSet<>();
    private int next;

    Placement(UUID owner, ServerLevel level, List<Change> changes) {
        this.owner = owner;
        this.level = level;
        this.changes = changes;
        for (Change change : changes) positions.add(change.pos);
    }

    /** The changes placed so far. */
    List<Change> placed() {
        return changes.subList(0, next);
    }

    /** @return true when the whole build is in place */
    boolean step(int budget) {
        while (next < changes.size() && budget-- > 0) {
            Change change = changes.get(next++);
            BlockState now = level.getBlockState(change.pos);
            if (now != change.old) {
                // Something changed it since the check. Grass turning to dirt is fine; a chest is not.
                if (!BlockRules.replaceable(now) && !(change.fluidOk && now.is(Blocks.WATER))) {
                    change.skipped = true;
                    continue;
                }
                change.old = now;
            }
            level.setBlock(change.pos, change.placed, FLAGS);
        }
        if (next < changes.size()) return false;
        settle(level, changes);
        return true;
    }

    /** Lets the world react once, after all the blocks are in. */
    static void settle(ServerLevel level, List<Change> changes) {
        for (Change change : changes) {
            BlockState state = level.getBlockState(change.pos);
            level.blockUpdated(change.pos, state.getBlock());
            state.updateNeighbourShapes(level, change.pos, Block.UPDATE_CLIENTS);
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) level.scheduleTick(change.pos, fluid.getType(), fluid.getType().getTickDelay(level));
        }
    }
}
