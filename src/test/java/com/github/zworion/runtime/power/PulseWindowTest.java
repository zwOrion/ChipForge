package com.github.zworion.runtime.power;

import com.github.zworion.chip.model.ChipTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片输入脉冲频率窗口测试。
 *
 * <p>这些测试固定 v0.1.0 的超频核心规则：窗口长度为 20 Tick，
 * 判断条件是窗口平均输入脉冲次数大于芯片等级每 Tick 上限，等于上限时不熔毁。</p>
 */
class PulseWindowTest {
    /**
     * 没有输入脉冲时窗口平均值应为 0，并且不会超过任何芯片等级上限。
     */
    @Test
    void zeroPulseDoesNotExceedLimit() {
        PulseWindow window = new PulseWindow();

        assertEquals(0.0D, window.averagePerTick(100L));
        assertFalse(window.exceedsLimit(ChipTier.COPPER, 100L));
        assertFalse(window.exceedsLimit(ChipTier.IRON, 100L));
        assertFalse(window.exceedsLimit(ChipTier.GOLD, 100L));
    }

    /**
     * 铜基芯片 20 Tick 内 20 次脉冲正好等于 1 次/Tick 上限，不应触发超频熔毁。
     */
    @Test
    void copperChipBoundaryEqualToLimitIsAllowed() {
        PulseWindow window = new PulseWindow();

        recordPulsesAtSameTick(window, 20, 5L);

        assertEquals(1.0D, window.averagePerTick(5L));
        assertFalse(window.exceedsLimit(ChipTier.COPPER, 5L));
    }

    /**
     * 铜基芯片 20 Tick 内 21 次脉冲会让平均值大于 1 次/Tick，应触发超频熔毁。
     */
    @Test
    void copperChipExceedingLimitBurns() {
        PulseWindow window = new PulseWindow();

        recordPulsesAtSameTick(window, 21, 5L);

        assertEquals(1.05D, window.averagePerTick(5L));
        assertTrue(window.exceedsLimit(ChipTier.COPPER, 5L));
    }

    /**
     * 铁基和金基芯片应使用由每秒上限除以 20 得到的每 Tick 平均上限。
     */
    @Test
    void higherTiersUsePerTickAverageLimits() {
        PulseWindow ironWindow = new PulseWindow();
        PulseWindow goldWindow = new PulseWindow();

        recordPulsesAtSameTick(ironWindow, 80, 8L);
        recordPulsesAtSameTick(goldWindow, 200, 8L);

        assertEquals(4.0D, ironWindow.averagePerTick(8L));
        assertEquals(10.0D, goldWindow.averagePerTick(8L));
        assertFalse(ironWindow.exceedsLimit(ChipTier.IRON, 8L));
        assertFalse(goldWindow.exceedsLimit(ChipTier.GOLD, 8L));

        ironWindow.recordPulse(8L);
        goldWindow.recordPulse(8L);

        assertTrue(ironWindow.exceedsLimit(ChipTier.IRON, 8L));
        assertTrue(goldWindow.exceedsLimit(ChipTier.GOLD, 8L));
    }

    /**
     * 窗口推进超过 20 Tick 后，旧桶里的脉冲应被清除，不再影响新的平均值。
     */
    @Test
    void oldPulsesExpireAfterWindowMovesForward() {
        PulseWindow window = new PulseWindow();
        recordPulsesAtSameTick(window, 21, 0L);

        assertTrue(window.exceedsLimit(ChipTier.COPPER, 0L));
        assertEquals(0.0D, window.averagePerTick(20L));
        assertFalse(window.exceedsLimit(ChipTier.COPPER, 20L));
    }

    /**
     * reset 会清空所有桶，并让窗口从下一次传入的游戏时间重新开始。
     */
    @Test
    void resetClearsAllRuntimeState() {
        PulseWindow window = new PulseWindow();
        recordPulsesAtSameTick(window, 21, 0L);

        window.reset();

        assertEquals(0.0D, window.averagePerTick(0L));
        assertFalse(window.exceedsLimit(ChipTier.COPPER, 0L));
    }

    /**
     * 在同一个 Tick 记录指定数量的输入脉冲。
     *
     * @param window 待写入的频率窗口。
     * @param count 写入次数。
     * @param gameTime 服务端游戏时间 Tick。
     */
    private static void recordPulsesAtSameTick(PulseWindow window, int count, long gameTime) {
        for (int i = 0; i < count; i++) {
            window.recordPulse(gameTime);
        }
    }
}
