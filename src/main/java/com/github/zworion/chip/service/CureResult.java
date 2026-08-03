package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;

import java.util.List;

public record CureResult(
        boolean successful,
        ChipSnapshot chip,
        List<String> errors
) {
    public CureResult {
        errors = List.copyOf(errors);
    }
}
