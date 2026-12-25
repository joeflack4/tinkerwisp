package dev.tinkerwisp.common.builder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static dev.tinkerwisp.common.builder.PlanBlock.*;

/** The builders, ported from Speech Craft's generators (GPL-3.0). Keys are catalogue structure ids. */
public final class Structures {
    private static final Palette WOODEN = new Palette(OAK_PLANKS, OAK_LOG, BRICKS, OAK_PLANKS);
    private static final Palette STONE = new Palette(STONE_BRICKS, COBBLESTONE, COBBLESTONE, COBBLESTONE);
    private static final List<String> SIZES = List.of("tiny", "small", "medium", "large", "huge");

    private static final Map<String, Consumer<Canvas>> BUILDERS = new LinkedHashMap<>();

    static {
        BUILDERS.put("house", Structures::house);
        BUILDERS.put("cabin", Structures::cabin);
        BUILDERS.put("tower", Structures::tower);
        BUILDERS.put("wall", Structures::wall);
        BUILDERS.put("bridge", Structures::bridge);
        BUILDERS.put("fountain", Structures::fountain);
        BUILDERS.put("well", Structures::well);
        BUILDERS.put("pyramid", Structures::pyramid);
        BUILDERS.put("campfire", Structures::campfire);
        BUILDERS.put("path", Structures::path);
        BUILDERS.put("garden", Structures::garden);
    }

    private Structures() {
    }

    public static boolean has(String structure) {
        return BUILDERS.containsKey(structure);
    }

    /** @param size a catalogue size id, tiny .. huge */
    public static BuildPlan build(String structure, String size, String material, long seed, Env env) {
        Consumer<Canvas> builder = BUILDERS.get(structure);
        int step = SIZES.indexOf(size) + 1;
        if (builder == null || step == 0) throw new IllegalArgumentException("Unknown build " + size + " " + structure);
        Canvas canvas = new Canvas(env, step, material, seed);
        builder.accept(canvas);
        return canvas.plan();
    }

    private static void room(Canvas c, Palette p, int hu, int hw, int h) {
        for (int v = 1; v <= h; v++) {
            for (int u = -hu; u <= hu; u++) {
                for (int w = -hw; w <= hw; w++) {
                    boolean edgeU = Math.abs(u) == hu;
                    boolean edgeW = Math.abs(w) == hw;
                    if (!edgeU && !edgeW) continue;
                    boolean corner = edgeU && edgeW;
                    boolean windowRow = v >= 2 && v <= Math.max(2, h - 1);
                    int along = edgeU ? w : u;
                    boolean spot = w == -hw ? Math.abs(u) == 2 : Math.abs(along) % 2 == 1;
                    boolean window = !corner && windowRow && spot && Math.abs(along) < (edgeU ? hw : hu);
                    c.set(u, v, w, corner ? p.trim() : window ? GLASS : p.wall());
                }
            }
        }
        // Door frame.
        for (int u : new int[] {-1, 1}) {
            c.set(u, 1, -hw, p.trim());
            c.set(u, 2, -hw, p.trim());
        }
        c.set(0, 3, -hw, p.trim());
        c.door(0, 1, -hw);
    }

    private static void gableRoof(Canvas c, Palette p, int hu, int hw, int base) {
        for (int i = 0; i <= hu + 1; i++) {
            int u = hu + 1 - i;
            int v = base + i;
            for (int w = -hw - 1; w <= hw + 1; w++) {
                c.set(-u, v, w, p.roof());
                c.set(u, v, w, p.roof());
            }
            for (int x = -u + 1; x < u; x++) {
                c.set(x, v, -hw, p.wall());
                c.set(x, v, hw, p.wall());
            }
        }
    }

    private static void house(Canvas c) {
        Palette p = Palette.of(c.material, WOODEN);
        int hu = c.pick(2, 3, 3, 4, 5);
        int hw = c.pick(2, 2, 3, 3, 4);
        int h = c.pick(3, 3, 4, 4, 5);
        c.prepare(hu, hw, h + hu + 3, COBBLESTONE, p.floor());
        room(c, p, hu, hw, h);
        gableRoof(c, p, hu, hw, h + 1);
        c.lamp(-hu + 1, 1, hw - 1);
        c.lamp(hu - 1, 1, -hw + 1);
        for (int v = h + 1; v <= h + hu + 2; v++) c.set(hu - 1, v, hw - 1, COBBLESTONE);
        // Flowers either side of the door.
        int off = Math.max(2, hu - 1);
        for (int u : new int[] {-off, off}) {
            c.set(u, 0, -hw - 1, GRASS_BLOCK);
            c.set(u, 1, -hw - 1, u < 0 ? POPPY : DANDELION);
        }
    }

    private static void cabin(Canvas c) {
        Palette p = Palette.of(c.material, new Palette(OAK_LOG, COBBLESTONE, SPRUCE_PLANKS, OAK_PLANKS));
        int hu = c.pick(2, 2, 3, 3, 4);
        int hw = c.pick(2, 2, 2, 3, 3);
        c.prepare(hu, hw, 7, COBBLESTONE, p.floor());
        room(c, p, hu, hw, 3);
        c.fill(-hu - 1, 4, -hw - 1, hu + 1, 4, hw + 1, p.roof());
        c.fill(-hu + 1, 5, -hw, hu - 1, 5, hw, p.roof());
        c.set(0, 3, 0, LANTERN, Facing.FRONT, Part.HANGING);
        c.set(hu - 1, 1, hw - 1, OAK_PLANKS);
    }

    private interface Spot {
        void at(int u, int w, boolean edge);
    }

    private static boolean inDisc(int r, int u, int w) {
        return u * u + w * w <= r * r + r * 0.8;
    }

    private static void disc(int r, Spot spot) {
        for (int u = -r; u <= r; u++) {
            for (int w = -r; w <= r; w++) {
                if (!inDisc(r, u, w)) continue;
                spot.at(u, w, !inDisc(r, u + 1, w) || !inDisc(r, u - 1, w)
                        || !inDisc(r, u, w + 1) || !inDisc(r, u, w - 1));
            }
        }
    }

    private static void tower(Canvas c) {
        Palette p = Palette.of(c.material, STONE);
        int r = c.pick(2, 2, 3, 3, 4);
        int h = c.pick(7, 10, 13, 17, 21);
        c.prepare(r + 1, r + 1, h + 4, COBBLESTONE);
        disc(r, (u, w, edge) -> {
            c.set(u, 0, w, p.floor());
            if (edge) {
                for (int v = 1; v <= h; v++) {
                    boolean window = v % 4 == 3 && (u == 0 || w == 0);
                    c.set(u, v, w, window ? GLASS : p.wall());
                }
            }
            c.set(u, h + 1, w, p.floor());
            if (edge) {
                c.set(u, h + 2, w, p.trim());
                if (Math.floorMod(u + w, 2) == 0) c.set(u, h + 3, w, p.trim());
            }
        });
        c.door(0, 1, -r);
        // A ladder up a middle post, through a hole to the roof.
        c.fill(0, 1, 1, 0, h, 1, p.trim());
        for (int v = 1; v <= h + 1; v++) c.set(0, v, 0, LADDER, Facing.FRONT, Part.NONE);
        c.lamp(-1, 1, 0);
        c.lamp(-1, h + 2, 0);
    }

    private static void wall(Canvas c) {
        Palette p = Palette.of(c.material, STONE);
        int half = c.pick(4, 6, 8, 10, 12);
        int h = c.pick(3, 4, 5, 6, 7);
        c.prepare(half, 1, h + 4, COBBLESTONE);
        for (int u = -half; u <= half; u++) {
            int top = Math.abs(u) >= half - 1 ? h + 2 : h;
            for (int v = 0; v <= top; v++) {
                for (int w = 0; w <= 1; w++) c.set(u, v, w, v == top ? p.trim() : p.wall());
            }
            if (u % 2 == 0) c.set(u, top + 1, 0, p.trim());
        }
        // The gateway.
        for (int u = -1; u <= 1; u++) {
            for (int v = 1; v <= Math.min(3, h - 1); v++) {
                for (int w = 0; w <= 1; w++) c.set(u, v, w, AIR);
            }
        }
        c.lamp(-2, 1, -1);
        c.lamp(2, 1, -1);
        for (int u : new int[] {-2, 2}) c.set(u, 0, -1, p.floor());
    }

    private static void bridge(Canvas c) {
        Palette p = Palette.of(c.material, new Palette(OAK_PLANKS, OAK_LOG, OAK_PLANKS, OAK_PLANKS));
        int len = c.pick(7, 11, 15, 19, 25);
        int half = len / 2;
        c.base(Math.max(c.env().ground(0, -half - 1), c.env().ground(0, half + 1)));
        // Over water the deck stays above the waves.
        for (int i = 0; i < 16 && c.env().water(0, c.base() + 1, 0); i++) c.base(c.base() + 1);
        c.expectFluid();
        for (int w = -half; w <= half; w++) {
            int rise = (int) Math.round(Math.cos((w / (half + 1.0)) * (Math.PI / 2)) * Math.min(2, len / 6.0));
            for (int u = -1; u <= 1; u++) {
                c.set(u, rise, w, p.floor());
                for (int v = rise + 1; v <= rise + 3; v++) c.set(u, v, w, AIR);
            }
            for (int u : new int[] {-2, 2}) {
                c.set(u, rise, w, p.trim());
                c.set(u, rise + 1, w, p.wall());
            }
            if (Math.abs(w) == half / 2 || Math.abs(w) == half) {
                for (int u : new int[] {-2, 2}) {
                    for (int v = Math.max(rise - 12, c.groundAt(u, w) + 1); v < rise; v++) c.set(u, v, w, p.trim());
                }
            }
        }
    }

    private static void fountain(Canvas c) {
        Palette p = Palette.of(c.material, STONE);
        int r = c.pick(2, 2, 3, 4, 5);
        int h = c.pick(2, 3, 3, 4, 5);
        c.prepare(r, r, h + 3, COBBLESTONE);
        disc(r, (u, w, edge) -> {
            c.set(u, 0, w, p.floor());
            c.set(u, 1, w, edge ? p.wall() : WATER);
        });
        for (int v = 1; v <= h; v++) c.set(0, v, 0, p.trim());
        // One source on top: it falls back into the basin and does not spill over the rim.
        c.set(0, h + 1, 0, WATER);
    }

    private static void well(Canvas c) {
        Palette p = Palette.of(c.material, new Palette(COBBLESTONE, OAK_LOG, OAK_PLANKS, COBBLESTONE));
        int depth = c.pick(2, 3, 3, 4, 5);
        int roof = c.pick(3, 4, 4, 5, 5);
        c.prepare(2, 2, roof + 2, COBBLESTONE);
        for (int u = -1; u <= 1; u++) {
            for (int w = -1; w <= 1; w++) {
                boolean mid = u == 0 && w == 0;
                for (int v = -depth; v <= 1; v++) c.set(u, v, w, mid ? WATER : p.wall());
                c.set(u, -depth - 1, w, p.floor());
            }
        }
        for (int u : new int[] {-1, 1}) {
            for (int v = 2; v < roof; v++) c.set(u, v, 0, p.trim());
        }
        c.fill(-2, roof, -1, 2, roof, 1, p.roof());
        c.fill(-1, roof + 1, 0, 1, roof + 1, 0, p.roof());
    }

    private static void pyramid(Canvas c) {
        PlanBlock sand = SANDSTONE;
        Palette p = Palette.of(c.material, new Palette(sand, CUT_SANDSTONE, sand, SMOOTH_SANDSTONE));
        int r = c.pick(3, 4, 6, 8, 10);
        c.prepare(r, r, r + 2, p.wall(), p.floor());
        for (int i = 0; i <= r; i++) c.fill(-r + i, 1 + i, -r + i, r - i, 1 + i, r - i, p.wall());
        c.lamp(0, r + 2, 0);
        for (int w = -r; w <= 0; w++) c.fill(0, 1, w, 0, 2, w, AIR);
        c.lamp(0, 1, 0);
        c.door(0, 1, -r);
    }

    private static void path(Canvas c) {
        PlanBlock floor = Palette.of(c.material, STONE).floor();
        int len = c.pick(6, 10, 16, 24, 34);
        int start = -(len / 2);
        for (int w = start; w < start + len; w++) {
            for (int u = -1; u <= 1; u++) {
                int g = c.groundAt(u, w);
                c.set(u, g, w, c.rand(u, w) < 0.2 ? STONE_BRICKS : floor);
                for (int v = g + 1; v <= g + 2; v++) c.set(u, v, w, AIR);
            }
            if ((w - start) % 8 == 4) {
                int g = c.groundAt(2, w);
                c.fill(2, g + 1, w, 2, g + 2, w, OAK_LOG);
                c.lamp(2, g + 3, w);
            }
        }
    }

    private static void garden(Canvas c) {
        PlanBlock edge = Palette.of(c.material, new Palette(OAK_PLANKS, OAK_LOG, OAK_PLANKS, OAK_PLANKS)).wall();
        int r = c.pick(2, 3, 4, 5, 6);
        c.prepare(r, r, 4, DIRT);
        for (int u = -r; u <= r; u++) {
            for (int w = -r; w <= r; w++) {
                boolean rim = Math.abs(u) == r || Math.abs(w) == r;
                boolean row = w % 2 == 0;
                c.set(u, 0, w, rim ? edge : row ? GRASS_BLOCK : DIRT);
                if (!rim && row) {
                    double roll = c.rand(u, w);
                    c.set(u, 1, w, roll < 0.45 ? POPPY : roll < 0.8 ? DANDELION : OAK_LEAVES);
                }
            }
        }
    }

    private static void campfire(Canvas c) {
        Palette p = Palette.of(c.material, new Palette(COBBLESTONE, OAK_LOG, OAK_LOG, DIRT));
        int bench = c.pick(0, 0, 1, 1, 2);
        int reach = c.pick(1, 2, 3, 3, 4);
        c.prepare(reach, reach, 4, DIRT);
        c.set(0, 0, 0, COBBLESTONE);
        c.set(0, 1, 0, CAMPFIRE);
        for (int u = -1; u <= 1; u++) {
            for (int w = -1; w <= 1; w++) {
                boolean corner = u != 0 && w != 0;
                if ((u != 0 || w != 0) && (c.size > 1 || !corner)) {
                    c.set(u, 0, w, p.floor());
                    c.set(u, 1, w, p.wall());
                }
            }
        }
        if (c.size >= 3) {
            // Benches lie along the side they are on.
            for (int i = -bench; i <= bench; i++) {
                for (int u : new int[] {-reach, reach}) c.set(u, 1, i, p.trim(), Facing.BACK, Part.NONE);
                c.set(i, 1, reach, p.trim(), Facing.RIGHT, Part.NONE);
            }
        }
    }
}
