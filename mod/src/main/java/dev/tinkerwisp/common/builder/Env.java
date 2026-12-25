package dev.tinkerwisp.common.builder;

/** What a builder may ask about the place, in the same local coordinates it draws in. */
public interface Env {
    /** Height of the highest ground block in a column (ignores trees, plants and water). */
    int ground(int u, int w);

    boolean water(int u, int v, int w);

    Env FLAT = new Env() {
        @Override
        public int ground(int u, int w) {
            return 0;
        }

        @Override
        public boolean water(int u, int v, int w) {
            return false;
        }
    };
}
