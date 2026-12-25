package dev.tinkerwisp.common.builder;

/** @param fluidOk the builder expects this position may hold water */
public record Cell(PlanBlock block, Facing facing, Part part, boolean fluidOk) {
}
