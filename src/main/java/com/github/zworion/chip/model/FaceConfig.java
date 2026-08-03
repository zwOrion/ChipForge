package com.github.zworion.chip.model;

import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.Map;

public record FaceConfig(Map<Direction, FaceMode> modes) {
    public FaceConfig {
        EnumMap<Direction, FaceMode> normalized = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            normalized.put(direction, modes.getOrDefault(direction, FaceMode.DISABLED));
        }
        modes = Map.copyOf(normalized);
    }

    public FaceMode mode(Direction direction) {
        return modes.getOrDefault(direction, FaceMode.DISABLED);
    }

    public boolean hasInput() {
        return modes.containsValue(FaceMode.INPUT);
    }

    public boolean hasOutput() {
        return modes.containsValue(FaceMode.OUTPUT);
    }

    public static FaceConfig allDisabled() {
        EnumMap<Direction, FaceMode> modes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            modes.put(direction, FaceMode.DISABLED);
        }
        return new FaceConfig(modes);
    }
}
