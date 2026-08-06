package com.github.zworion.runtime.signal;

/**
 * 固定 20 Tick 窗口的可见脉冲生成器。
 *
 * <p>该类只负责把“每 20 Tick 需要产生多少次激活”转换为逐 Tick 的 true/false 输出，
 * 不依赖 Minecraft 世界对象，因此可以被测试方块、后续独立时钟或纯 Java 测试复用。
 * 当前生成器刻意限制为最多 10 次可见脉冲/20 Tick，因为真实可见红石脉冲需要至少一个关闭 Tick
 * 才能形成下一次 0 -> 有效电平的上升沿。</p>
 */
public final class FixedWindowPulseGenerator {
    /**
     * 调度窗口长度，单位为 Tick。
     *
     * <p>20 Tick 对应 Minecraft 默认 1 秒，也与芯片超频统计窗口保持一致。</p>
     */
    public static final int WINDOW_TICKS = 20;

    /**
     * 单个 20 Tick 窗口内最多可见激活次数。
     *
     * <p>该值为窗口长度的一半，保证任意两次激活之间至少隔着一个关闭 Tick，从而形成稳定的 0101 脉冲。</p>
     */
    public static final int MAX_VISIBLE_PULSES_PER_WINDOW = WINDOW_TICKS / 2;

    /**
     * 当前窗口内已经推进到的 Tick 下标。
     *
     * <p>取值范围为 0-19。每次 tick 后向前推进一格，到窗口末尾后回到 0。</p>
     */
    private int tickIndex;

    /**
     * 推进一个 Tick 并判断本 Tick 是否应输出有效脉冲。
     *
     * <p>算法使用离散窗口分布：比较当前 Tick 前后累计应发脉冲数的差值。
     * 这样能保证每 20 Tick 恰好输出指定次数，并尽量把脉冲均匀分布在窗口内。</p>
     *
     * @param pulsesPerWindow 目标 20 Tick 内激活次数；会被限制到 0-10。
     * @return 本 Tick 需要输出有效电平时返回 true，否则返回 false。
     */
    public boolean tick(int pulsesPerWindow) {
        int normalized = clampPulses(pulsesPerWindow);
        int previousTotal = tickIndex * normalized / WINDOW_TICKS;
        int nextTotal = (tickIndex + 1) * normalized / WINDOW_TICKS;
        tickIndex = (tickIndex + 1) % WINDOW_TICKS;
        return nextTotal > previousTotal;
    }

    /**
     * 重置调度窗口。
     *
     * <p>频率配置变化时调用，避免新频率沿用旧窗口进度导致第一秒内脉冲数量不可预测。</p>
     */
    public void reset() {
        tickIndex = 0;
    }

    /**
     * 归一化窗口脉冲数。
     *
     * @param pulsesPerWindow 外部传入的目标脉冲数。
     * @return 0-10 范围内的安全脉冲数。
     */
    private static int clampPulses(int pulsesPerWindow) {
        return Math.max(0, Math.min(MAX_VISIBLE_PULSES_PER_WINDOW, pulsesPerWindow));
    }
}
