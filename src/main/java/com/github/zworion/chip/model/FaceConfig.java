package com.github.zworion.chip.model;

import net.minecraft.core.Direction;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 芯片六面引脚配置。
 *
 * <p>需求规定“一个面 = 一个引脚”，因此该模型始终包含 Minecraft 六个 Direction。
 * 缺省或空值方向会被归一化为 DISABLED，便于 NBT 读取和 GUI 编辑保持稳定结构。</p>
 *
 * @param modes 六个方向对应的输入、输出或禁用模式。
 */
public record FaceConfig(Map<Direction, FaceMode> modes) {
    /**
     * 归一化六面配置。
     *
     * <p>这里强制补齐 Direction.values() 的全部方向，避免下游红石读取和 NBT 写入处理缺失 key。</p>
     */
    public FaceConfig {
        Objects.requireNonNull(modes, "modes");
        EnumMap<Direction, FaceMode> normalized = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            normalized.put(direction, Objects.requireNonNullElse(modes.get(direction), FaceMode.DISABLED));
        }
        modes = Map.copyOf(normalized);
    }

    /**
     * 查询指定方向的面模式。
     *
     * @param direction Minecraft 方块方向。
     * @return 该方向的配置模式；缺失时按禁用处理。
     */
    public FaceMode mode(Direction direction) {
        return modes.getOrDefault(direction, FaceMode.DISABLED);
    }

    /**
     * 判断是否至少存在一个输入面。
     *
     * @return 存在输入面时返回 true。
     */
    public boolean hasInput() {
        return modes.containsValue(FaceMode.INPUT);
    }

    /**
     * 判断是否至少存在一个输出面。
     *
     * @return 存在输出面时返回 true。
     */
    public boolean hasOutput() {
        return modes.containsValue(FaceMode.OUTPUT);
    }

    /**
     * 统计输入面数量。
     *
     * @return 六个方向中配置为输入的面数量。
     */
    public long inputCount() {
        return modes.values().stream()
                .filter(mode -> mode == FaceMode.INPUT)
                .count();
    }

    /**
     * 统计输出面数量。
     *
     * @return 六个方向中配置为输出的面数量。
     */
    public long outputCount() {
        return modes.values().stream()
                .filter(mode -> mode == FaceMode.OUTPUT)
                .count();
    }

    /**
     * 创建修改单个方向后的新配置。
     *
     * @param direction 要修改的 Minecraft 方块方向。
     * @param mode 新的面模式。
     * @return 包含修改结果的新 FaceConfig；原对象保持不可变。
     */
    public FaceConfig withMode(Direction direction, FaceMode mode) {
        EnumMap<Direction, FaceMode> changed = new EnumMap<>(Direction.class);
        changed.putAll(modes);
        changed.put(Objects.requireNonNull(direction, "direction"), Objects.requireNonNull(mode, "mode"));
        return new FaceConfig(changed);
    }

    /**
     * 校验逻辑芯片可运行所需的最小面配置。
     *
     * @return 空列表代表通过校验；否则包含中文错误信息。
     */
    public List<String> validateForLogicChip() {
        if (!hasInput() && !hasOutput()) {
            return List.of("至少需要配置一个输入面和一个输出面");
        }
        if (!hasInput()) {
            return List.of("至少需要配置一个输入面");
        }
        if (!hasOutput()) {
            return List.of("至少需要配置一个输出面");
        }
        return List.of();
    }

    /**
     * 创建六个方向全部禁用的默认配置。
     *
     * @return 全部方向均为 DISABLED 的配置对象。
     */
    public static FaceConfig allDisabled() {
        EnumMap<Direction, FaceMode> modes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            modes.put(direction, FaceMode.DISABLED);
        }
        return new FaceConfig(modes);
    }

    /**
     * 判断六个方向是否全部禁用。
     *
     * @return 全部方向都是 DISABLED 时返回 true。
     */
    public boolean isAllDisabled() {
        return modes.values().stream().allMatch(mode -> mode == FaceMode.DISABLED);
    }
}
