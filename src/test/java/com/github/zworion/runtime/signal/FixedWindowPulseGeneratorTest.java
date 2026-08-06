package com.github.zworion.runtime.signal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 固定窗口脉冲生成器测试。
 *
 * <p>这些测试锁定频率测试方块依赖的基础时序行为，避免后续调整独立时钟时破坏测试方块的 0101 输出语义。</p>
 */
final class FixedWindowPulseGeneratorTest {
    /**
     * 验证 5 次/20 Tick 的脉冲数量准确且没有连续开启 Tick。
     */
    @Test
    void fivePulsesPerWindowProduceFiveVisibleActivations() {
        FixedWindowPulseGenerator generator = new FixedWindowPulseGenerator();

        boolean previous = false;
        int pulses = 0;
        for (int i = 0; i < FixedWindowPulseGenerator.WINDOW_TICKS; i++) {
            boolean current = generator.tick(5);
            if (current) {
                pulses++;
            }
            assertFalse(previous && current);
            previous = current;
        }

        assertEquals(5, pulses);
    }

    /**
     * 验证最大可见频率会形成标准 0101 交替脉冲。
     */
    @Test
    void maxVisibleFrequencyAlternatesOffAndOn() {
        FixedWindowPulseGenerator generator = new FixedWindowPulseGenerator();

        for (int i = 0; i < FixedWindowPulseGenerator.WINDOW_TICKS; i++) {
            boolean current = generator.tick(FixedWindowPulseGenerator.MAX_VISIBLE_PULSES_PER_WINDOW);
            assertEquals(i % 2 == 1, current);
        }
    }

    /**
     * 验证超过上限的频率会被钳制为最大可见频率。
     */
    @Test
    void overLimitFrequencyIsClampedToVisibleMaximum() {
        FixedWindowPulseGenerator generator = new FixedWindowPulseGenerator();

        int pulses = 0;
        for (int i = 0; i < FixedWindowPulseGenerator.WINDOW_TICKS; i++) {
            if (generator.tick(100)) {
                pulses++;
            }
        }

        assertEquals(FixedWindowPulseGenerator.MAX_VISIBLE_PULSES_PER_WINDOW, pulses);
    }

    /**
     * 验证重置后窗口从头开始，保证配置变化后的第一轮输出可预测。
     */
    @Test
    void resetRestartsThePulseWindow() {
        FixedWindowPulseGenerator generator = new FixedWindowPulseGenerator();

        generator.tick(10);
        generator.tick(10);
        generator.reset();

        assertFalse(generator.tick(10));
    }
}
