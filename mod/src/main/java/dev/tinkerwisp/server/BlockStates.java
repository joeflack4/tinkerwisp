package dev.tinkerwisp.server;

import dev.tinkerwisp.common.builder.Cell;
import dev.tinkerwisp.common.builder.Facing;
import dev.tinkerwisp.common.builder.Part;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The one place where the builders' blocks become real block states. */
final class BlockStates {
    private BlockStates() {
    }

    /** @param forward the way the player is looking */
    static Direction direction(Facing facing, Direction forward) {
        return switch (facing) {
            case FRONT -> forward.getOpposite();
            case BACK -> forward;
            case LEFT -> forward.getCounterClockWise();
            case RIGHT -> forward.getClockWise();
        };
    }

    static BlockState of(Cell cell, Direction forward) {
        Direction facing = direction(cell.facing(), forward);
        Block block = switch (cell.block()) {
            case AIR -> Blocks.AIR;
            case OAK_PLANKS -> Blocks.OAK_PLANKS;
            case SPRUCE_PLANKS -> Blocks.SPRUCE_PLANKS;
            case OAK_LOG -> Blocks.OAK_LOG;
            case OAK_LEAVES -> Blocks.OAK_LEAVES;
            case BRICKS -> Blocks.BRICKS;
            case STONE_BRICKS -> Blocks.STONE_BRICKS;
            case COBBLESTONE -> Blocks.COBBLESTONE;
            case SANDSTONE -> Blocks.SANDSTONE;
            case CUT_SANDSTONE -> Blocks.CUT_SANDSTONE;
            case SMOOTH_SANDSTONE -> Blocks.SMOOTH_SANDSTONE;
            case GLASS -> Blocks.GLASS;
            case WHITE_WOOL -> Blocks.WHITE_WOOL;
            case SNOW_BLOCK -> Blocks.SNOW_BLOCK;
            case PACKED_ICE -> Blocks.PACKED_ICE;
            case DIRT -> Blocks.DIRT;
            case GRASS_BLOCK -> Blocks.GRASS_BLOCK;
            case POPPY -> Blocks.POPPY;
            case DANDELION -> Blocks.DANDELION;
            case OAK_DOOR -> Blocks.OAK_DOOR;
            case LADDER -> Blocks.LADDER;
            case LANTERN -> Blocks.LANTERN;
            case CAMPFIRE -> Blocks.CAMPFIRE;
            case WATER -> Blocks.WATER;
        };
        BlockState state = block.defaultBlockState();
        return switch (cell.block()) {
            case OAK_DOOR -> state.setValue(DoorBlock.FACING, facing)
                    .setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
                    .setValue(DoorBlock.HALF, cell.part() == Part.UPPER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
            case LADDER -> state.setValue(LadderBlock.FACING, facing);
            case LANTERN -> state.setValue(LanternBlock.HANGING, cell.part() == Part.HANGING);
            case CAMPFIRE -> state.setValue(CampfireBlock.FACING, facing);
            // Leaves that never wither.
            case OAK_LEAVES -> state.setValue(LeavesBlock.PERSISTENT, true);
            // A log facing FRONT (the default) stands upright; BACK or RIGHT lays it along that line.
            case OAK_LOG -> cell.facing() == Facing.FRONT ? state
                    : state.setValue(RotatedPillarBlock.AXIS, facing.getAxis());
            default -> state;
        };
    }
}
