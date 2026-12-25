package dev.tinkerwisp.common.builder;

/** The blocks builders may use. The server maps each to a real block state in one place. */
public enum PlanBlock {
    AIR, OAK_PLANKS, SPRUCE_PLANKS, OAK_LOG, OAK_LEAVES, BRICKS, STONE_BRICKS, COBBLESTONE,
    SANDSTONE, CUT_SANDSTONE, SMOOTH_SANDSTONE, GLASS, WHITE_WOOL, SNOW_BLOCK, PACKED_ICE,
    DIRT, GRASS_BLOCK, POPPY, DANDELION, OAK_DOOR, LADDER, LANTERN, CAMPFIRE, WATER;

    /** Placed after the blocks that hold it up. */
    public boolean attached() {
        return this == POPPY || this == DANDELION || this == OAK_DOOR || this == LADDER
                || this == LANTERN || this == CAMPFIRE || this == WATER;
    }
}
