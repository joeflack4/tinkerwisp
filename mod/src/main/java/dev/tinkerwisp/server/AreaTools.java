package dev.tinkerwisp.server;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Plans the changes for flatten and light_up. */
final class AreaTools {
    private static final int FLATTEN_HEIGHT = 12;
    private static final int FLATTEN_DEPTH = 4;

    private AreaTools() {
    }

    static int flattenRadius(String size) {
        return switch (size) {
            case "small" -> 4;
            case "large" -> 10;
            default -> 7;
        };
    }

    /**
     * Removes natural ground at and above feet level and fills shallow holes below it. A column holding
     * anything else (a build, a tree, water) is left exactly as it is.
     */
    static List<Change> flatten(ServerLevel level, BlockPos feet, String size) {
        int r = flattenRadius(size);
        List<Change> out = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z > r * r + r) continue;
                BlockPos column = feet.offset(x, 0, z);
                if (!level.hasChunk(column.getX() >> 4, column.getZ() >> 4) || !onlyNatural(level, column)) continue;
                for (int y = FLATTEN_HEIGHT; y >= 0; y--) {
                    BlockPos pos = column.above(y);
                    if (!level.getBlockState(pos).isAir()) {
                        out.add(new Change(pos, Blocks.AIR.defaultBlockState(), false));
                    }
                }
                fillHole(level, column.below(), out);
            }
        }
        out.sort(Comparator.comparingInt((Change c) -> c.placed.isAir() ? 0 : 1)
                .thenComparingInt(c -> c.placed.isAir() ? -c.pos.getY() : c.pos.getY()));
        return out;
    }

    private static boolean onlyNatural(ServerLevel level, BlockPos column) {
        // One higher than what is removed, so nothing is left resting on a removed block.
        for (int y = 0; y <= FLATTEN_HEIGHT + 1; y++) {
            BlockState state = level.getBlockState(column.above(y));
            if (!BlockRules.replaceable(state)) return false;
        }
        return true;
    }

    private static void fillHole(ServerLevel level, BlockPos top, List<Change> out) {
        for (int depth = 0; depth <= FLATTEN_DEPTH; depth++) {
            BlockState state = level.getBlockState(top.below(depth));
            if (state.isAir() || BlockRules.plant(state)) continue;
            // Only a hole with natural ground at its bottom: a made floor means somebody's room.
            if (!BlockRules.natural(state)) return;
            for (int d = depth - 1; d >= 0; d--) {
                out.add(new Change(top.below(d), (d == 0 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), false));
            }
            return;
        }
    }

    /** Torches on dark, solid, natural ground, at least four apart, nearest first. */
    static List<Change> lightUp(ServerLevel level, BlockPos feet, String size) {
        int r = switch (size) {
            case "small" -> 6;
            case "large" -> 16;
            default -> 10;
        };
        int max = switch (size) {
            case "small" -> 8;
            case "large" -> 32;
            default -> 16;
        };
        List<BlockPos> columns = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (x * x + z * z <= r * r + r) columns.add(feet.offset(x, 0, z));
            }
        }
        columns.sort(Comparator.comparingDouble(p -> p.distSqr(feet)));
        List<Change> out = new ArrayList<>();
        for (BlockPos column : columns) {
            if (out.size() >= max) break;
            if (!level.hasChunk(column.getX() >> 4, column.getZ() >> 4)) continue;
            for (int y = 4; y >= -4; y--) {
                BlockPos pos = column.above(y);
                if (!darkSpot(level, pos)) continue;
                if (out.stream().noneMatch(c -> c.pos.distManhattan(pos) < 5)) {
                    out.add(new Change(pos, Blocks.TORCH.defaultBlockState(), false));
                }
                break;
            }
        }
        return out;
    }

    private static boolean darkSpot(ServerLevel level, BlockPos pos) {
        BlockState here = level.getBlockState(pos);
        BlockState below = level.getBlockState(pos.below());
        return (here.isAir() || BlockRules.plant(here)) && BlockRules.natural(below)
                && below.isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBrightness(LightLayer.BLOCK, pos) < 8;
    }
}
