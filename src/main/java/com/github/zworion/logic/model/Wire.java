package com.github.zworion.logic.model;

public record Wire(
        String id,
        PortRef from,
        PortRef to
) {
}
