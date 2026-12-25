package dev.tinkerwisp.server;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/**
 * The fixed lists of what may be replaced. Deliberately short: anything crafted (planks, cobblestone,
 * bricks, sandstone, concrete, wool, glass), any log or leaf (a tree cannot be told from a player's
 * cabin), farmland, paths and every block with an inventory is left alone.
 */
public final class BlockRules {
    /** Ground the world generates. */
    public static final Set<Block> NATURAL_GROUND = Set.of(
            Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.PODZOL, Blocks.ROOTED_DIRT,
            Blocks.MYCELIUM, Blocks.MUD,
            Blocks.STONE, Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE, Blocks.DEEPSLATE, Blocks.TUFF,
            Blocks.SAND, Blocks.RED_SAND, Blocks.GRAVEL, Blocks.CLAY);

    /** Wild plants and loose snow. */
    public static final Set<Block> PLANTS = Set.of(
            Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN, Blocks.DEAD_BUSH,
            Blocks.DANDELION, Blocks.POPPY, Blocks.SNOW);

    private BlockRules() {
    }

    public static boolean natural(BlockState state) {
        return NATURAL_GROUND.contains(state.getBlock());
    }

    public static boolean plant(BlockState state) {
        return PLANTS.contains(state.getBlock()) && state.getFluidState().isEmpty();
    }

    /** Air, a wild plant, loose snow or natural ground: never anything with an inventory. */
    public static boolean replaceable(BlockState state) {
        return !state.hasBlockEntity() && (state.isAir() || plant(state) || natural(state));
    }
}
