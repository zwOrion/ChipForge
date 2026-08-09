package com.github.zworion.testchip.model;

/**
 * 测试芯片箱中的预设芯片分类。
 *
 * <p>分类只影响客户端 GUI 的筛选和展示顺序，不参与芯片 NBT，也不影响服务端发放校验。
 * 新增分类时需要同步语言文件，避免筛选按钮显示原始翻译键。</p>
 */
public enum TestChipCategory {
    /**
     * 基础逻辑门分类。
     */
    BASIC_GATE("screen.chipforge.test_chip_box.category.basic_gate"),

    /**
     * 组合逻辑分类。
     */
    COMBINATIONAL("screen.chipforge.test_chip_box.category.combinational"),

    /**
     * 压力测试分类。
     */
    STRESS("screen.chipforge.test_chip_box.category.stress");

    /**
     * 分类名称语言键。
     */
    private final String translationKey;

    /**
     * 构造测试芯片分类。
     *
     * @param translationKey 分类名称语言键。
     */
    TestChipCategory(String translationKey) {
        this.translationKey = translationKey;
    }

    /**
     * 获取分类名称语言键。
     *
     * @return 可交给 Component.translatable 的语言键。
     */
    public String translationKey() {
        return translationKey;
    }
}
