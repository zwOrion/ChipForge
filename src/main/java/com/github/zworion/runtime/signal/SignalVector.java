package com.github.zworion.runtime.signal;

import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.Map;

public record SignalVector(Map<Direction, Integer> values) {
    public static final int MIN_SIGNAL = 0;
    public static final int MAX_SIGNAL = 15;

    public SignalVector {
        EnumMap<Direction, Integer> normalized = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            normalized.put(direction, clamp(values.getOrDefault(direction, MIN_SIGNAL)));
        }
        values = Map.copyOf(normalized);
    }

    public int get(Direction direction) {
        return values.getOrDefault(direction, MIN_SIGNAL);
    }

    public static SignalVector zero() {
        EnumMap<Direction, Integer> values = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            values.put(direction, MIN_SIGNAL);
        }
        return new SignalVector(values);
    }

    private static int clamp(int value) {
        return Math.max(MIN_SIGNAL, Math.min(MAX_SIGNAL, value));
    }
}
