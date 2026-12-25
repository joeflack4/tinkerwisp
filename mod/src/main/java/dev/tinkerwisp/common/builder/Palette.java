package dev.tinkerwisp.common.builder;

import static dev.tinkerwisp.common.builder.PlanBlock.*;

public record Palette(PlanBlock wall, PlanBlock trim, PlanBlock roof, PlanBlock floor) {
    public static Palette of(String material, Palette auto) {
        return switch (material) {
            case "auto" -> auto;
            case "wood" -> new Palette(OAK_PLANKS, OAK_LOG, SPRUCE_PLANKS, OAK_PLANKS);
            case "stone" -> new Palette(STONE_BRICKS, COBBLESTONE, COBBLESTONE, COBBLESTONE);
            case "brick" -> new Palette(BRICKS, STONE_BRICKS, OAK_PLANKS, OAK_PLANKS);
            case "sandstone" -> new Palette(SANDSTONE, CUT_SANDSTONE, SMOOTH_SANDSTONE, SMOOTH_SANDSTONE);
            case "glass" -> new Palette(GLASS, WHITE_WOOL, GLASS, OAK_PLANKS);
            case "snow" -> new Palette(SNOW_BLOCK, PACKED_ICE, SNOW_BLOCK, SNOW_BLOCK);
            default -> throw new IllegalArgumentException("Unknown material " + material);
        };
    }
}
