package com.github.zworion.runtime.signal;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 六面红石信号快照测试。
 *
 * <p>这些测试固定 4.1 信号规则中的基础值域行为：缺失方向补 0、越界信号夹取到 0-15，
 * 以及输出 Map 不允许外部修改。</p>
 */
class SignalVectorTest {
    /**
     * 缺失方向应自动补 0，避免执行器读取未配置方向时报空。
     */
    @Test
    void missingDirectionsDefaultToZero() {
        SignalVector vector = new SignalVector(Map.of(Direction.NORTH, 12));

        assertEquals(12, vector.get(Direction.NORTH));
        assertEquals(0, vector.get(Direction.SOUTH));
        assertEquals(0, vector.get(Direction.EAST));
        assertEquals(0, vector.get(Direction.WEST));
        assertEquals(0, vector.get(Direction.UP));
        assertEquals(0, vector.get(Direction.DOWN));
    }

    /**
     * 越界信号应被夹取到红石合法范围 0-15。
     */
    @Test
    void signalValuesAreClampedToRedstoneRange() {
        SignalVector vector = new SignalVector(Map.of(
                Direction.NORTH, -5,
                Direction.SOUTH, 30
        ));

        assertEquals(0, vector.get(Direction.NORTH));
        assertEquals(15, vector.get(Direction.SOUTH));
    }

    /**
     * zero 工厂方法应创建六面全 0 的信号快照。
     */
    @Test
    void zeroCreatesAllZeroVector() {
        SignalVector vector = SignalVector.zero();

        for (Direction direction : Direction.values()) {
            assertEquals(0, vector.get(direction));
        }
    }

    /**
     * 信号快照对外暴露的 Map 应不可变，避免执行中途被调用方修改。
     */
    @Test
    void valuesMapIsImmutable() {
        SignalVector vector = SignalVector.zero();

        assertThrows(UnsupportedOperationException.class, () -> vector.values().put(Direction.NORTH, 15));
    }

    /**
     * 0 到有效电平应被识别为一次有效激活沿。
     */
    @Test
    void zeroToPositiveSignalIsRisingActivation() {
        SignalVector previous = SignalVector.zero();
        SignalVector current = new SignalVector(Map.of(Direction.NORTH, 1));

        assertTrue(current.hasRisingActivationFrom(previous));
    }

    /**
     * 有效电平下降到 0 不应计入有效激活次数。
     */
    @Test
    void positiveToZeroSignalIsNotRisingActivation() {
        SignalVector previous = new SignalVector(Map.of(Direction.NORTH, 15));
        SignalVector current = SignalVector.zero();

        assertFalse(current.hasRisingActivationFrom(previous));
    }

    /**
     * 有效电平之间的强度变化不应重复计入有效激活次数。
     */
    @Test
    void positiveSignalStrengthChangeIsNotRisingActivation() {
        SignalVector previous = new SignalVector(Map.of(Direction.NORTH, 1));
        SignalVector current = new SignalVector(Map.of(Direction.NORTH, 15));

        assertFalse(current.hasRisingActivationFrom(previous));
    }
}
