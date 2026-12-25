package dev.tinkerwisp.server;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** One block the helper changes: what was there and what it put. */
public final class Change {
    final BlockPos pos;
    BlockState old;
    final BlockState placed;
    final boolean fluidOk;
    /** Set when the spot changed before the helper got to it, so nothing was placed. */
    boolean skipped;

    Change(BlockPos pos, BlockState old, BlockState placed, boolean fluidOk) {
        this.pos = pos.immutable();
        this.old = old;
        this.placed = placed;
        this.fluidOk = fluidOk;
    }

    Change(BlockPos pos, BlockState placed, boolean fluidOk) {
        this(pos, null, placed, fluidOk);
    }
}
