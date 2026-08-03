package com.github.zworion.logic.model;

import java.util.List;

public record LogicGraph(
        int schemaVersion,
        List<LogicElement> elements,
        List<Wire> wires
) {
    public static final int CURRENT_SCHEMA_VERSION = 1;

    public LogicGraph {
        elements = List.copyOf(elements);
        wires = List.copyOf(wires);
    }

    public static LogicGraph empty() {
        return new LogicGraph(CURRENT_SCHEMA_VERSION, List.of(), List.of());
    }
}
