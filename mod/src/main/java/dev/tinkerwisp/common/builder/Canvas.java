package dev.tinkerwisp.common.builder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Draws in local coordinates: u = the player's right, v = up, w = away from the player,
 * so the face at negative w is the one the player sees. v = 0 is the floor of the build.
 * Ported from Speech Craft (GPL-3.0).
 */
public final class Canvas {
    /** How far a build reaches down to fill the gap under its floor. */
    static final int MAX_UNDER = 8;

    private final LinkedHashMap<Pos, Cell> cells = new LinkedHashMap<>();
    private final Env env;
    private final long seed;
    /** 1 (tiny) .. 5 (huge). */
    final int size;
    final String material;
    private int base;
    private boolean fluidOk;

    Canvas(Env env, int size, String material, long seed) {
        this.env = env;
        this.size = size;
        this.material = material;
        this.seed = seed;
        this.base = env.ground(0, 0);
    }

    int pick(int tiny, int small, int medium, int large, int huge) {
        return new int[] {tiny, small, medium, large, huge}[size - 1];
    }

    Env env() {
        return env;
    }

    int base() {
        return base;
    }

    void base(int value) {
        base = value;
    }

    /** From now on, what is drawn may replace water. */
    void expectFluid() {
        fluidOk = true;
    }

    void set(int u, int v, int w, PlanBlock block) {
        set(u, v, w, block, Facing.FRONT, Part.NONE);
    }

    void set(int u, int v, int w, PlanBlock block, Facing facing, Part part) {
        cells.put(new Pos(u, base + v, w), new Cell(block, facing, part, fluidOk));
    }

    void fill(int u0, int v0, int w0, int u1, int v1, int w1, PlanBlock block) {
        for (int v = v0; v <= v1; v++) {
            for (int u = u0; u <= u1; u++) {
                for (int w = w0; w <= w1; w++) set(u, v, w, block);
            }
        }
    }

    /** A shut door two blocks high, on the side of its cell toward the player. */
    void door(int u, int v, int w) {
        set(u, v, w, PlanBlock.OAK_DOOR, Facing.BACK, Part.LOWER);
        set(u, v + 1, w, PlanBlock.OAK_DOOR, Facing.BACK, Part.UPPER);
    }

    /** A lantern standing on the block below. */
    void lamp(int u, int v, int w) {
        set(u, v, w, PlanBlock.LANTERN);
    }

    /** Ground height relative to the floor at a local column. */
    int groundAt(int u, int w) {
        return env.ground(u, w) - base;
    }

    /** Put the floor at the median ground height under the footprint. */
    void level(int hu, int hw) {
        List<Integer> heights = new ArrayList<>();
        for (int u = -hu; u <= hu; u++) {
            for (int w = -hw; w <= hw; w++) heights.add(env.ground(u, w));
        }
        Collections.sort(heights);
        base = heights.get(heights.size() / 2);
    }

    /** Level, fill gaps under the floor and clear what is above it. */
    void prepare(int hu, int hw, int height, PlanBlock under, PlanBlock floor) {
        level(hu, hw);
        for (int u = -hu; u <= hu; u++) {
            for (int w = -hw; w <= hw; w++) {
                for (int v = Math.max(-MAX_UNDER, groundAt(u, w) + 1); v < 0; v++) set(u, v, w, under);
                if (floor != null) set(u, 0, w, floor);
                for (int v = 1; v <= height; v++) set(u, v, w, PlanBlock.AIR);
            }
        }
    }

    void prepare(int hu, int hw, int height, PlanBlock under) {
        prepare(hu, hw, height, under, null);
    }

    /** A number in [0, 1) that depends only on the seed and the three inputs. */
    double rand(int a, int b) {
        long h = seed * 0x9E3779B97F4A7C15L + a * 0xC2B2AE3D27D4EB4FL + b * 0x165667B19E3779F9L;
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 32;
        return (h >>> 11) * 0x1.0p-53;
    }

    BuildPlan plan() {
        return BuildPlan.of(new LinkedHashMap<>(cells), base);
    }
}
