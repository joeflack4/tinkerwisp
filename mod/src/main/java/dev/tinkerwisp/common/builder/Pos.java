package dev.tinkerwisp.common.builder;

/** u = the player's right, v = up (0 = the ground block under the player), w = away from the player. */
public record Pos(int u, int v, int w) {
}
