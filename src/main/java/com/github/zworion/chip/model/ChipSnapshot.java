package com.github.zworion.chip.model;

import com.github.zworion.logic.model.LogicGraph;

import java.util.Optional;
import java.util.UUID;

public record ChipSnapshot(
        int schemaVersion,
        UUID chipId,
        ChipTier tier,
        ChipStatus status,
        String name,
        int threshold,
        int cureCount,
        int lastSealedComplexity,
        FaceConfig faceConfig,
        LogicGraph graph,
        Optional<BurntChipMetadata> burntMetadata
) {
}
