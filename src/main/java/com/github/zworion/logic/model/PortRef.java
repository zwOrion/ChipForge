package com.github.zworion.logic.model;

public record PortRef(
        String ownerId,
        String portId
) {
    public boolean isExternalPin() {
        return ownerId != null && ownerId.startsWith("pin:");
    }
}
