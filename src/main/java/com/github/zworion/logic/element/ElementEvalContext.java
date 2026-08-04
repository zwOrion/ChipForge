package com.github.zworion.logic.element;

import com.github.zworion.runtime.signal.SignalVector;

/**
 * 单个元件执行时的上下文。
 *
 * <p>上下文承载芯片级规则，例如全局阈值和红石信号范围。元件定义通过上下文判断真假和夹取输出，
 * 避免每个元件重复实现阈值、0-15 范围等公共规则。</p>
 *
 * @param threshold 芯片全局真假判断阈值，合法范围为 0-15。
 */
public record ElementEvalContext(int threshold) {
    /**
     * 校验执行上下文。
     */
    public ElementEvalContext {
        if (threshold < SignalVector.MIN_SIGNAL || threshold > SignalVector.MAX_SIGNAL) {
            throw new IllegalArgumentException("threshold must be between 0 and 15");
        }
    }

    /**
     * 判断信号是否为真。
     *
     * @param signal 红石信号强度。
     * @return 信号强度大于等于全局阈值时返回 true。
     */
    public boolean isHigh(int signal) {
        return clampSignal(signal) >= threshold;
    }

    /**
     * 将布尔值转换为红石信号强度。
     *
     * @param value 布尔结果。
     * @return true 输出 15，false 输出 0。
     */
    public int boolSignal(boolean value) {
        return value ? SignalVector.MAX_SIGNAL : SignalVector.MIN_SIGNAL;
    }

    /**
     * 将整数夹取到红石信号合法范围。
     *
     * @param value 原始信号值。
     * @return 夹取到 0-15 后的值。
     */
    public int clampSignal(int value) {
        return Math.max(SignalVector.MIN_SIGNAL, Math.min(SignalVector.MAX_SIGNAL, value));
    }
}
