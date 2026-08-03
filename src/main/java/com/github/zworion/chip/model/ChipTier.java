package com.github.zworion.chip.model;

public enum ChipTier {
    BASIC(20, 20, 1, 3),
    ADVANCED(50, 80, 4, 5),
    ELITE(120, 200, 10, 8);

    private final int complexityLimit;
    private final int pulsePerSecondLimit;
    private final int pulsePerTickLimit;
    private final int safeCureCount;

    ChipTier(int complexityLimit, int pulsePerSecondLimit, int pulsePerTickLimit, int safeCureCount) {
        this.complexityLimit = complexityLimit;
        this.pulsePerSecondLimit = pulsePerSecondLimit;
        this.pulsePerTickLimit = pulsePerTickLimit;
        this.safeCureCount = safeCureCount;
    }

    public int complexityLimit() {
        return complexityLimit;
    }

    public int pulsePerSecondLimit() {
        return pulsePerSecondLimit;
    }

    public int pulsePerTickLimit() {
        return pulsePerTickLimit;
    }

    public int safeCureCount() {
        return safeCureCount;
    }
}
