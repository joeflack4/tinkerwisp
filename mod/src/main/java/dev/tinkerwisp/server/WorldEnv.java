package dev.tinkerwisp.server;

import dev.tinkerwisp.common.builder.Env;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;

/** The builders' view of the world around one spot. */
final class WorldEnv implements Env {
    private final ServerLevel level;
    private final BlockPos origin;
    private final Direction forward;
    /** Set when a builder asked about a part of the world that is not loaded. */
    boolean unloaded;

    /** @param origin local (0, 0, 0): a ground-level block */
    WorldEnv(ServerLevel level, BlockPos origin, Direction forward) {
        this.level = level;
        this.origin = origin;
        this.forward = forward;
    }

    BlockPos world(int u, int v, int w) {
        Direction right = forward.getClockWise();
        return origin.offset(right.getStepX() * u + forward.getStepX() * w, v,
                right.getStepZ() * u + forward.getStepZ() * w);
    }

    @Override
    public int ground(int u, int w) {
        BlockPos.MutableBlockPos pos = world(u, 1, w).mutable();
        if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            unloaded = true;
            return 0;
        }
        int v = 1;
        if (solid(pos)) {
            // A rise: climb to its top, but not far.
            while (v < 12 && solid(pos.move(Direction.UP))) v++;
        } else {
            do {
                pos.move(Direction.DOWN);
                v--;
            } while (v > -32 && !solid(pos));
        }
        return v;
    }

    private boolean solid(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.blocksMotion() && state.getFluidState().isEmpty()
                && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS);
    }

    @Override
    public boolean water(int u, int v, int w) {
        BlockPos pos = world(u, v, w);
        return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4) && level.getFluidState(pos).is(FluidTags.WATER);
    }
}
