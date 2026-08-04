package com.github.zworion.runtime.power;

import com.github.zworion.chip.model.ChipTier;

/**
 * 芯片输入信号脉冲频率窗口。
 *
 * <p>需求规定每次“输入端收到一次信号变化”只计 1 次脉冲，不统计内部元件触发次数。
 * 本类只维护 20 Tick 环形窗口，调用方负责在输入变化时调用 recordPulse。</p>
 */
public final class PulseWindow {
    /**
     * 频率统计窗口长度，单位为 Tick。
     *
     * <p>20 Tick 对应 Minecraft 默认 1 秒，用于把每秒频率上限换算为每 Tick 平均上限。</p>
     */
    public static final int WINDOW_TICKS = 20;

    /**
     * 环形桶数组，每个桶记录对应 Tick 内的输入脉冲次数。
     */
    private final int[] buckets = new int[WINDOW_TICKS];

    /**
     * 最后一次推进窗口的游戏时间。
     */
    private long lastTick = Long.MIN_VALUE;

    /**
     * 记录一次输入信号脉冲。
     *
     * @param gameTime 当前服务端游戏时间 Tick。
     */
    public void recordPulse(long gameTime) {
        rotateTo(gameTime);
        buckets[(int) (gameTime % WINDOW_TICKS)]++;
    }

    /**
     * 计算当前窗口内平均每 Tick 脉冲次数。
     *
     * @param gameTime 当前服务端游戏时间 Tick。
     * @return 最近 20 Tick 的平均输入脉冲次数。
     */
    public double averagePerTick(long gameTime) {
        rotateTo(gameTime);
        int total = 0;
        for (int bucket : buckets) {
            total += bucket;
        }
        return total / (double) WINDOW_TICKS;
    }

    /**
     * 判断当前窗口是否超过芯片等级频率上限。
     *
     * @param tier 芯片等级。
     * @param gameTime 当前服务端游戏时间 Tick。
     * @return 窗口平均脉冲次数大于等级每 Tick 上限时返回 true。
     */
    public boolean exceedsLimit(ChipTier tier, long gameTime) {
        return averagePerTick(gameTime) > tier.pulsePerTickLimit();
    }

    /**
     * 清空窗口内所有脉冲记录。
     *
     * <p>芯片从草稿、固化、熔毁或区块重新加载等生命周期边界重新开始统计时调用。
     * 重置后下一次 recordPulse 或 averagePerTick 会以新的 gameTime 作为窗口起点，
     * 避免旧运行状态影响新一轮超频判断。</p>
     */
    public void reset() {
        for (int i = 0; i < buckets.length; i++) {
            buckets[i] = 0;
        }
        lastTick = Long.MIN_VALUE;
    }

    /**
     * 将环形窗口推进到指定 Tick。
     *
     * <p>推进过程中会清空跨过的桶，避免旧 Tick 的脉冲在窗口外继续影响平均值。
     * 如果服务器停顿超过窗口长度，则最多清空完整窗口即可。</p>
     *
     * @param gameTime 目标服务端游戏时间 Tick。
     */
    private void rotateTo(long gameTime) {
        if (lastTick == Long.MIN_VALUE) {
            lastTick = gameTime;
            return;
        }
        long elapsed = gameTime - lastTick;
        if (elapsed <= 0) {
            return;
        }
        int steps = (int) Math.min(elapsed, WINDOW_TICKS);
        for (int i = 1; i <= steps; i++) {
            buckets[(int) ((lastTick + i) % WINDOW_TICKS)] = 0;
        }
        lastTick = gameTime;
    }
}
