package com.github.zworion.chip.service;

/**
 * 固化成本预览结果。
 *
 * @param complexity 当前逻辑图复杂度。
 * @param withinComplexityLimit 是否处于芯片等级复杂度上限内。
 */
public record CurePreview(
        int complexity,
        boolean withinComplexityLimit
) {
}
