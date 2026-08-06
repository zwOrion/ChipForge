package com.github.zworion.runtime.signal;

import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.Map;

/**
 * 六面红石信号快照。
 *
 * <p>SignalVector 始终包含六个方向的红石强度，并将所有值限制在 0-15。
 * 它用于芯片逻辑输入和输出结果传递，不直接读取或写入世界。</p>
 *
 * @param values 每个方块方向对应的红石信号强度。
 */
public record SignalVector(Map<Direction, Integer> values) {
    /**
     * 红石信号最小强度。
     */
    public static final int MIN_SIGNAL = 0;

    /**
     * 红石信号最大强度。
     */
    public static final int MAX_SIGNAL = 15;

    /**
     * 归一化六面信号。
     *
     * <p>缺失方向按 0 处理，越界值会被夹取到 0-15，确保逻辑执行器不用重复做红石范围防御。</p>
     */
    public SignalVector {
        EnumMap<Direction, Integer> normalized = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            normalized.put(direction, clamp(values.getOrDefault(direction, MIN_SIGNAL)));
        }
        values = Map.copyOf(normalized);
    }

    /**
     * 获取指定方向的信号强度。
     *
     * @param direction Minecraft 方块方向。
     * @return 该方向红石强度，范围为 0-15。
     */
    public int get(Direction direction) {
        return values.getOrDefault(direction, MIN_SIGNAL);
    }

    /**
     * 判断当前信号快照相对上一快照是否出现有效激活沿。
     *
     * <p>红石强度 1-15 都视为有效电平。只要任一方向从 0 变为有效值，就算出现一次激活；
     * 从有效值降为 0、有效值之间变化或保持不变都不算新的激活。调用方可以先把非输入面归零，
     * 再用该方法判断芯片输入是否应计入超频窗口。</p>
     *
     * @param previous 上一次信号快照。
     * @return 当前快照存在 0 到有效电平激活沿时返回 true。
     */
    public boolean hasRisingActivationFrom(SignalVector previous) {
        for (Direction direction : Direction.values()) {
            if (previous.get(direction) == MIN_SIGNAL && get(direction) > MIN_SIGNAL) {
                return true;
            }
        }
        return false;
    }

    /**
     * 创建六面全 0 的信号快照。
     *
     * @return 所有方向均为 0 的 SignalVector。
     */
    public static SignalVector zero() {
        EnumMap<Direction, Integer> values = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            values.put(direction, MIN_SIGNAL);
        }
        return new SignalVector(values);
    }

    /**
     * 将输入值限制到红石合法范围。
     *
     * @param value 原始信号值。
     * @return 夹取到 0-15 后的信号值。
     */
    private static int clamp(int value) {
        return Math.max(MIN_SIGNAL, Math.min(MAX_SIGNAL, value));
    }
}
