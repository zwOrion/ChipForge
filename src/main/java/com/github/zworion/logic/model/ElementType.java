package com.github.zworion.logic.model;

public enum ElementType {
    AND(2, 1, 1),
    OR(2, 1, 1),
    NOT(1, 1, 1),
    NAND(2, 1, 1),
    NOR(2, 1, 1),
    XOR(2, 1, 2),
    ADD(2, 1, 3),
    SUB(2, 1, 3),
    CMP(2, 1, 3),
    MAP(0, 0, 5);

    private final int fixedInputCount;
    private final int fixedOutputCount;
    private final int complexityWeight;

    ElementType(int fixedInputCount, int fixedOutputCount, int complexityWeight) {
        this.fixedInputCount = fixedInputCount;
        this.fixedOutputCount = fixedOutputCount;
        this.complexityWeight = complexityWeight;
    }

    public int fixedInputCount() {
        return fixedInputCount;
    }

    public int fixedOutputCount() {
        return fixedOutputCount;
    }

    public int complexityWeight() {
        return complexityWeight;
    }

    public boolean hasConfigurablePorts() {
        return this == MAP;
    }
}
