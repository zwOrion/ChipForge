package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;

import java.util.List;

public record SaveDraftResult(
        boolean successful,
        ChipSnapshot chip,
        List<String> errors
) {
    public SaveDraftResult {
        errors = List.copyOf(errors);
    }
}
