package dev.tinkerwisp.common.builder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every block a build changes, so it can be checked, counted and undone as a whole.
 *
 * @param floor height of the build's ground floor
 */
public record BuildPlan(Map<Pos, Cell> cells, int floor) {
    /** Supporting blocks first, bottom-up; then the things that hang on them, bottom-up. */
    public List<Map.Entry<Pos, Cell>> ordered() {
        List<Map.Entry<Pos, Cell>> out = new ArrayList<>(cells.entrySet());
        out.sort(Comparator.<Map.Entry<Pos, Cell>, Boolean>comparing(e -> e.getValue().block().attached())
                .thenComparingInt(e -> e.getKey().v()));
        return out;
    }

    /** The nearest row of the build, as a distance from its centre. */
    public int minW() {
        return cells.keySet().stream().mapToInt(Pos::w).min().orElse(0);
    }

    static BuildPlan of(LinkedHashMap<Pos, Cell> cells, int floor) {
        return new BuildPlan(Collections.unmodifiableMap(cells), floor);
    }
}
