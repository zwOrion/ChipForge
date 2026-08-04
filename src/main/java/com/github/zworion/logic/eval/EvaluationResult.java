package com.github.zworion.logic.eval;

import com.github.zworion.runtime.signal.SignalVector;

/**
 * 逻辑图执行结果。
 *
 * <p>当前 v0.1.0 只需要输出引脚信号；后续如需调试波形或元件中间值，可在不改变执行器副作用边界的前提下扩展。</p>
 *
 * @param outputs 外部输出面对应的红石信号强度。
 */
public record EvaluationResult(
        SignalVector outputs
) {
}
