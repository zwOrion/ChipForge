package com.github.zworion.chip.model;

public record BurntChipMetadata(
        ChipTier tier,
        int complexity,
        BurnReason burnReason
) {
}
