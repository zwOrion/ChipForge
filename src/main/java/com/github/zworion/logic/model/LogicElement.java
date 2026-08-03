package com.github.zworion.logic.model;

import java.util.Map;

public record LogicElement(
        String id,
        ElementType type,
        int x,
        int y,
        Map<String, String> params
) {
    public LogicElement {
        params = Map.copyOf(params);
    }
}
