package dev.tinkerwisp;

import dev.tinkerwisp.common.builder.Env;
import dev.tinkerwisp.common.builder.Structures;
import dev.tinkerwisp.common.catalogue.Call;
import dev.tinkerwisp.common.catalogue.CallValidator;
import dev.tinkerwisp.common.catalogue.Catalogue;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CallValidatorTest {
    private final Catalogue catalogue = Catalogue.get();
    private final CallValidator validator = new CallValidator(catalogue);

    private Optional<Call> check(String line) {
        return CallValidator.parse(line).flatMap(validator::validate);
    }

    @Test
    void fillsDefaults() {
        assertEquals(Map.of("structure", "house", "size", "medium", "material", "auto"),
                check("build structure=house").orElseThrow().params());
        assertEquals("16", check("give_block block=glass").orElseThrow().param("amount"));
        assertTrue(check("undo").isPresent());
    }

    @Test
    void rejectsWhatIsNotInTheCatalogue() {
        for (String line : new String[] {
                "", "explode", "build", "build structure=castle", "build structure=house size=gigantic",
                "build structure=house colour=red", "undo now=yes", "give_block block=tnt",
                "give_block block=glass amount=1000", "set_time time=Night", "set_time", "build house",
                "build structure=house structure=tower", "build structure="}) {
            assertTrue(check(line).isEmpty(), line);
        }
        assertTrue(validator.validate(null).isEmpty());
        assertTrue(validator.validate(new Call(null, Map.of())).isEmpty());
    }

    @Test
    void everyStructureInTheCatalogueCanBeBuilt() {
        for (String structure : catalogue.options("build", "structure")) {
            assertTrue(Structures.has(structure), structure);
            for (String size : catalogue.options("build", "size")) {
                for (String material : catalogue.options("build", "material")) {
                    assertFalse(Structures.build(structure, size, material, 1, Env.FLAT).cells().isEmpty());
                }
            }
        }
    }
}
