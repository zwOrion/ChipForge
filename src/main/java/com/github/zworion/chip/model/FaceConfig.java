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
     * 围绕指定点击面执行一次顺时针旋转。
     *
     * <p>这里的“顺时针”以玩家点击该面时的外侧视角为准：点击哪一面，就把哪一面和对向面当作轴心，
     * 其余四个方向按固定环形顺序整体轮转 90 度。该方法只改外部引脚朝向，不改变每个面的输入、输出、禁用语义。</p>
     *
     * @param clickedFace 玩家点击到的方块面。
     * @return 旋转后的新六面配置。
     */
    public FaceConfig rotatedClockwiseAround(Direction clickedFace) {
        Objects.requireNonNull(clickedFace, "clickedFace");
        EnumMap<Direction, FaceMode> rotated = new EnumMap<>(modes);
        switch (clickedFace) {
            case UP -> rotateCycle(rotated, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);
            case DOWN -> rotateCycle(rotated, Direction.NORTH, Direction.WEST, Direction.SOUTH, Direction.EAST);
            case NORTH -> rotateCycle(rotated, Direction.UP, Direction.WEST, Direction.DOWN, Direction.EAST);
            case SOUTH -> rotateCycle(rotated, Direction.UP, Direction.EAST, Direction.DOWN, Direction.WEST);
            case EAST -> rotateCycle(rotated, Direction.UP, Direction.NORTH, Direction.DOWN, Direction.SOUTH);
            case WEST -> rotateCycle(rotated, Direction.UP, Direction.SOUTH, Direction.DOWN, Direction.NORTH);
        }
        return new FaceConfig(rotated);
    }

    /**
     * 按顺时针环形关系轮转四个方向的配置值。
     *
     * <p>调用方已经决定好视角对应的方向序列，这里只负责把旧值按环形顺序搬运到新方向上。</p>
     *
     * @param target 需要写回的新配置容器。
     * @param first 第一个方向。
     * @param second 第二个方向。
     * @param third 第三个方向。
     * @param fourth 第四个方向。
     */
    private void rotateCycle(EnumMap<Direction, FaceMode> target, Direction first, Direction second, Direction third, Direction fourth) {
        FaceMode firstMode = modes.get(first);
        FaceMode secondMode = modes.get(second);
        FaceMode thirdMode = modes.get(third);
        FaceMode fourthMode = modes.get(fourth);
        target.put(first, fourthMode);
        target.put(second, firstMode);
        target.put(third, secondMode);
        target.put(fourth, thirdMode);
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
