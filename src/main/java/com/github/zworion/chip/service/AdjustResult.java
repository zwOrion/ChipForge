package com.github.zworion.chip.service;

import com.github.zworion.chip.model.ChipSnapshot;

/**
 * 芯片调整操作结果。
 *
 * @param chip 调整后状态为 DRAFT 的芯片快照。
 */
public record AdjustResult(
        ChipSnapshot chip
) {
}
