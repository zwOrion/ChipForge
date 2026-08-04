package com.github.zworion.logic.model;

/**
 * 芯片内部支持的逻辑元件类型。
 *
 * <p>v0.1.0 只允许纯组合逻辑元件。独立时钟和延时元件是方块级元件，不允许进入芯片内部逻辑图。</p>
 */
public enum ElementType {
    /**
     * 与门，固定两个输入、一个输出。
     */
    AND(2, 1, 1),

    /**
     * 或门，固定两个输入、一个输出。
     */
    OR(2, 1, 1),

    /**
     * 非门，固定一个输入、一个输出。
     */
    NOT(1, 1, 1),

    /**
     * 与非门，固定两个输入、一个输出。
     */
    NAND(2, 1, 1),

    /**
     * 或非门，固定两个输入、一个输出。
     */
    NOR(2, 1, 1),

    /**
     * 异或门，固定两个输入、一个输出。
     */
    XOR(2, 1, 2),

    /**
     * 加法器，固定两个输入、一个输出，结果截断到 0-15。
     */
    ADD(2, 1, 3),

    /**
     * 减法器，固定两个输入、一个输出，结果截断到 0-15。
     */
    SUB(2, 1, 3),

    /**
     * 比较器，固定两个输入、一个输出，输出 0 或 15。
     */
    CMP(2, 1, 3),

    /**
     * 映射器，端口数量和映射表由参数配置。
     */
    MAP(0, 0, 5);

    /**
     * 固定输入端口数量。
     *
     * <p>MAP 使用 0 表示需要从参数中读取可配置端口数量。</p>
     */
    private final int fixedInputCount;

    /**
     * 固定输出端口数量。
     *
     * <p>MAP 使用 0 表示需要从参数中读取可配置端口数量。</p>
     */
    private final int fixedOutputCount;

    /**
     * 复杂度权重。
     *
     * <p>逻辑图复杂度计算会累加该权重，用于固化等级上限和材料消耗。</p>
     */
    private final int complexityWeight;

    /**
     * 构造元件类型定义。
     *
     * @param fixedInputCount 固定输入端口数量。
     * @param fixedOutputCount 固定输出端口数量。
     * @param complexityWeight 复杂度权重。
     */
    ElementType(int fixedInputCount, int fixedOutputCount, int complexityWeight) {
        this.fixedInputCount = fixedInputCount;
        this.fixedOutputCount = fixedOutputCount;
        this.complexityWeight = complexityWeight;
    }

    /**
     * 获取固定输入端口数量。
     *
     * @return 固定输入端口数量；可配置端口元件返回 0。
     */
    public int fixedInputCount() {
        return fixedInputCount;
    }

    /**
     * 获取固定输出端口数量。
     *
     * @return 固定输出端口数量；可配置端口元件返回 0。
     */
    public int fixedOutputCount() {
        return fixedOutputCount;
    }

    /**
     * 获取复杂度权重。
     *
     * @return 该元件计入逻辑图复杂度的权重。
     */
    public int complexityWeight() {
        return complexityWeight;
    }

    /**
     * 判断元件是否需要根据参数动态确定端口。
     *
     * @return MAP 等可配置端口元件返回 true。
     */
    public boolean hasConfigurablePorts() {
        return this == MAP;
    }
}
