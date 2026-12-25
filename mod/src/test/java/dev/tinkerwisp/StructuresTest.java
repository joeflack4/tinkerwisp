package dev.tinkerwisp;

import dev.tinkerwisp.common.builder.*;
import dev.tinkerwisp.common.catalogue.Catalogue;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StructuresTest {
    private final Catalogue catalogue = Catalogue.get();

    private static final Env HILLY = new Env() {
        @Override
        public int ground(int u, int w) {
            return Math.floorMod(u * 3 + w, 5) - 2;
        }

        @Override
        public boolean water(int u, int v, int w) {
            return false;
        }
    };

    @Test
    void everyBuildIsNonEmptySmallEnoughAndRepeatable() {
        for (Env env : List.of(Env.FLAT, HILLY)) {
            for (String structure : catalogue.options("build", "structure")) {
                for (String size : catalogue.options("build", "size")) {
                    for (String material : catalogue.options("build", "material")) {
                        String name = size + " " + material + " " + structure;
                        BuildPlan plan = Structures.build(structure, size, material, 7, env);
                        assertTrue(plan.cells().values().stream().anyMatch(c -> c.block() != PlanBlock.AIR), name);
                        assertTrue(plan.cells().size() < 6000, name + " has " + plan.cells().size());
                        assertEquals(plan, Structures.build(structure, size, material, 7, env), name);
                    }
                }
            }
        }
    }

    @Test
    void buildingsHaveAWholeDoorFacingThePlayer() {
        Set<String> withDoor = Set.of("house", "cabin", "tower", "pyramid");
        for (String structure : catalogue.options("build", "structure")) {
            for (String size : catalogue.options("build", "size")) {
                BuildPlan plan = Structures.build(structure, size, "auto", 1, Env.FLAT);
                var doors = plan.cells().entrySet().stream()
                        .filter(e -> e.getValue().block() == PlanBlock.OAK_DOOR).toList();
                assertEquals(withDoor.contains(structure) ? 2 : 0, doors.size(), size + " " + structure);
                if (doors.isEmpty()) continue;
                Pos lower = doors.stream().filter(e -> e.getValue().part() == Part.LOWER).findFirst()
                        .orElseThrow().getKey();
                Cell upper = plan.cells().get(new Pos(lower.u(), lower.v() + 1, lower.w()));
                assertEquals(Part.UPPER, upper.part());
                assertEquals(Facing.BACK, upper.facing());
                assertEquals(1, lower.v());
                assertTrue(lower.w() < 0, "the door is on the side toward the player");
            }
        }
    }

    @Test
    void specialBlocksAreThere() {
        assertTrue(uses("tower", PlanBlock.LADDER));
        assertTrue(uses("campfire", PlanBlock.CAMPFIRE));
        assertTrue(uses("fountain", PlanBlock.WATER));
        assertTrue(uses("well", PlanBlock.WATER));
        assertTrue(uses("house", PlanBlock.GLASS));
        assertTrue(uses("house", PlanBlock.LANTERN));
    }

    private boolean uses(String structure, PlanBlock block) {
        return Structures.build(structure, "medium", "auto", 1, Env.FLAT).cells().values().stream()
                .anyMatch(c -> c.block() == block);
    }

    @Test
    void attachedThingsComeAfterWhatHoldsThem() {
        var ordered = Structures.build("house", "medium", "auto", 1, Env.FLAT).ordered();
        boolean attached = false;
        for (var entry : ordered) {
            if (entry.getValue().block().attached()) attached = true;
            else assertFalse(attached);
        }
    }

    @Test
    void onlyTheBridgeMayReplaceWater() {
        for (String structure : catalogue.options("build", "structure")) {
            boolean fluid = Structures.build(structure, "medium", "auto", 1, Env.FLAT).cells().values().stream()
                    .anyMatch(Cell::fluidOk);
            assertEquals(structure.equals("bridge"), fluid, structure);
        }
    }

    @Test
    void theBridgeStaysAboveWater() {
        Env river = new Env() {
            @Override
            public int ground(int u, int w) {
                return Math.abs(w) < 4 ? -3 : 0;
            }

            @Override
            public boolean water(int u, int v, int w) {
                return Math.abs(w) < 4 && v <= 1 && v > -3;
            }
        };
        assertEquals(1, Structures.build("bridge", "medium", "auto", 1, river).floor());
    }
}
