package com.github.zworion.testchip.service;

import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.DefaultLogicGraphEngine;
import com.github.zworion.logic.LogicGraphEngine;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import com.github.zworion.testchip.model.TestChipCategory;
import com.github.zworion.testchip.model.TestChipDefinition;
import net.minecraft.core.Direction;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * 测试芯片预设目录。
 *
 * <p>该目录是测试芯片箱服务端发放和客户端展示的唯一数据来源。每个预设使用稳定 ID 生成 UUID，
 * 因此同一预设在不同时间、不同玩家处取出的 ItemStack 具有一致 NBT，可以正常堆叠。</p>
 */
public final class TestChipCatalog {
    /**
     * 单元件预设在 8x8 画布中的默认 X 坐标。
     *
     * <p>ChipEditorScreen 当前把 LogicElement.x/y 解释为画布格坐标，而不是像素坐标。
     * 测试芯片必须落在初始 0-7 可视范围内，否则玩家点击“调整”后会看到空画布。</p>
     */
    private static final int SINGLE_ELEMENT_X = 3;

    /**
     * 单元件预设在 8x8 画布中的默认 Y 坐标。
     */
    private static final int SINGLE_ELEMENT_Y = 3;

    /**
     * 半加器两个内部元件共用的默认 X 坐标。
     */
    private static final int HALF_ADDER_ELEMENT_X = 3;

    /**
     * 半加器 sum 元件的默认 Y 坐标。
     */
    private static final int HALF_ADDER_SUM_Y = 2;

    /**
     * 半加器 carry 元件的默认 Y 坐标。
     */
    private static final int HALF_ADDER_CARRY_Y = 4;

    /**
     * 逻辑图复杂度计算服务。
     *
     * <p>目录初始化时用它计算 lastSealedComplexity，保证预置固化芯片的复杂度与正式固化流程一致。</p>
     */
    private static final LogicGraphEngine LOGIC_ENGINE = new DefaultLogicGraphEngine();

    /**
     * 全部测试芯片定义，按 GUI 展示顺序排列。
     */
    private static final List<TestChipDefinition> DEFINITIONS = createDefinitions();

    /**
     * 预设 ID 到定义的索引。
     */
    private static final Map<String, TestChipDefinition> DEFINITIONS_BY_ID = indexDefinitions(DEFINITIONS);

    /**
     * 工具类不允许实例化。
     */
    private TestChipCatalog() {
    }

    /**
     * 获取全部测试芯片定义。
     *
     * @return 按展示顺序排列的不可变定义列表。
     */
    public static List<TestChipDefinition> all() {
        return DEFINITIONS;
    }

    /**
     * 根据稳定 ID 查找测试芯片定义。
     *
     * @param id 客户端提交或代码引用的预设 ID。
     * @return 匹配定义；未知 ID 返回空。
     */
    public static Optional<TestChipDefinition> find(String id) {
        return Optional.ofNullable(DEFINITIONS_BY_ID.get(id));
    }

    /**
     * 创建全部 v0.1.0 测试芯片定义。
     *
     * @return 不可变定义列表。
     */
    private static List<TestChipDefinition> createDefinitions() {
        java.util.ArrayList<TestChipDefinition> definitions = new java.util.ArrayList<>();
        for (ChipTier tier : ChipTier.values()) {
            definitions.add(fixedGate(tier, "and_gate", TestChipCategory.BASIC_GATE, "test_chip.and_gate", ElementType.AND));
            definitions.add(fixedGate(tier, "or_gate", TestChipCategory.BASIC_GATE, "test_chip.or_gate", ElementType.OR));
            definitions.add(notGate(tier));
            definitions.add(fixedGate(tier, "xor_gate", TestChipCategory.BASIC_GATE, "test_chip.xor_gate", ElementType.XOR));
            definitions.add(halfAdder(tier));
            definitions.add(fixedGate(tier, "comparator", TestChipCategory.COMBINATIONAL, "test_chip.comparator", ElementType.CMP));
            definitions.add(burnTestChip(tier));
        }
        return List.copyOf(definitions);
    }

    /**
     * 创建两个输入、一个输出的固定端口测试芯片。
     *
     * <p>预设统一使用西面和北面作为输入、东面作为输出，方便和频率测试方块、红石线进行手工验证。</p>
     *
     * @param id 预设 ID。
     * @param category 所属分类。
     * @param langSuffix 语言键后缀。
     * @param type 元件类型。
     * @return 固化测试芯片定义。
     */
    private static TestChipDefinition fixedGate(ChipTier tier, String id, TestChipCategory category, String langSuffix, ElementType type) {
        LogicElement element = new LogicElement("gate", type, SINGLE_ELEMENT_X, SINGLE_ELEMENT_Y, Map.of());
        LogicGraph graph = new LogicGraph(
                LogicGraph.CURRENT_SCHEMA_VERSION,
                List.of(element),
                List.of(
                        wire("w_in0", PortRefs.externalPin(Direction.WEST), new PortRef("gate", "in0")),
                        wire("w_in1", PortRefs.externalPin(Direction.NORTH), new PortRef("gate", "in1")),
                        wire("w_out", new PortRef("gate", "out"), PortRefs.externalPin(Direction.EAST))
                )
        );
        FaceConfig faces = faces(Map.of(
                Direction.WEST, FaceMode.INPUT,
                Direction.NORTH, FaceMode.INPUT,
                Direction.EAST, FaceMode.OUTPUT
        ));
        return definition(tierId(tier, id), category, tier, langSuffix, faces, graph);
    }

    /**
     * 创建非门测试芯片。
     *
     * @return 西入东出的非门固化芯片定义。
     */
    private static TestChipDefinition notGate(ChipTier tier) {
        LogicElement element = new LogicElement("not", ElementType.NOT, SINGLE_ELEMENT_X, SINGLE_ELEMENT_Y, Map.of());
        LogicGraph graph = new LogicGraph(
                LogicGraph.CURRENT_SCHEMA_VERSION,
                List.of(element),
                List.of(
                        wire("w_in", PortRefs.externalPin(Direction.WEST), new PortRef("not", "in0")),
                        wire("w_out", new PortRef("not", "out"), PortRefs.externalPin(Direction.EAST))
                )
        );
        FaceConfig faces = faces(Map.of(
                Direction.WEST, FaceMode.INPUT,
                Direction.EAST, FaceMode.OUTPUT
        ));
        return definition(tierId(tier, "not_gate"), TestChipCategory.BASIC_GATE, tier, "test_chip.not_gate", faces, graph);
    }

    /**
     * 创建半加器测试芯片。
     *
     * <p>西面和北面为两个输入，东面输出 sum，南面输出 carry。它覆盖多输出芯片的基础验收场景。</p>
     *
     * @return 半加器固化芯片定义。
     */
    private static TestChipDefinition halfAdder(ChipTier tier) {
        LogicElement xor = new LogicElement("sum", ElementType.XOR, HALF_ADDER_ELEMENT_X, HALF_ADDER_SUM_Y, Map.of());
        LogicElement and = new LogicElement("carry", ElementType.AND, HALF_ADDER_ELEMENT_X, HALF_ADDER_CARRY_Y, Map.of());
        LogicGraph graph = new LogicGraph(
                LogicGraph.CURRENT_SCHEMA_VERSION,
                List.of(xor, and),
                List.of(
                        wire("w_sum_in0", PortRefs.externalPin(Direction.WEST), new PortRef("sum", "in0")),
                        wire("w_sum_in1", PortRefs.externalPin(Direction.NORTH), new PortRef("sum", "in1")),
                        wire("w_carry_in0", PortRefs.externalPin(Direction.WEST), new PortRef("carry", "in0")),
                        wire("w_carry_in1", PortRefs.externalPin(Direction.NORTH), new PortRef("carry", "in1")),
                        wire("w_sum_out", new PortRef("sum", "out"), PortRefs.externalPin(Direction.EAST)),
                        wire("w_carry_out", new PortRef("carry", "out"), PortRefs.externalPin(Direction.SOUTH))
                )
        );
        FaceConfig faces = faces(Map.of(
                Direction.WEST, FaceMode.INPUT,
                Direction.NORTH, FaceMode.INPUT,
                Direction.EAST, FaceMode.OUTPUT,
                Direction.SOUTH, FaceMode.OUTPUT
        ));
        return definition(tierId(tier, "half_adder"), TestChipCategory.COMBINATIONAL, tier, "test_chip.half_adder", faces, graph);
    }

    /**
     * 创建熔毁压力测试芯片。
     *
     * <p>该预设使用铜基非门，只保留一个输入面，方便用频率测试方块直接超过铜基上限并观察熔毁。</p>
     *
     * @return 熔毁测试芯片定义。
     */
    private static TestChipDefinition burnTestChip(ChipTier tier) {
        LogicElement element = new LogicElement("burn_not", ElementType.NOT, SINGLE_ELEMENT_X, SINGLE_ELEMENT_Y, Map.of());
        LogicGraph graph = new LogicGraph(
                LogicGraph.CURRENT_SCHEMA_VERSION,
                List.of(element),
                List.of(
                        wire("w_in", PortRefs.externalPin(Direction.WEST), new PortRef("burn_not", "in0")),
                        wire("w_out", new PortRef("burn_not", "out"), PortRefs.externalPin(Direction.EAST))
                )
        );
        FaceConfig faces = faces(Map.of(
                Direction.WEST, FaceMode.INPUT,
                Direction.EAST, FaceMode.OUTPUT
        ));
        return definition(tierId(tier, "burn_test"), TestChipCategory.STRESS, tier, "test_chip.burn_test", faces, graph);
    }

    /**
     * 构造测试芯片定义并写入固化快照。
     *
     * @param id 预设 ID。
     * @param category 所属分类。
     * @param tier 芯片等级。
     * @param langSuffix 语言键后缀。
     * @param faces 六面配置。
     * @param graph 逻辑图。
     * @return 固化测试芯片定义。
     */
    private static TestChipDefinition definition(String id, TestChipCategory category, ChipTier tier, String langSuffix, FaceConfig faces, LogicGraph graph) {
        int complexity = LOGIC_ENGINE.complexityOf(graph);
        String nameKey = "item.chipforge.test_chip." + tier.serializedName() + "." + testChipKind(langSuffix);
        String displayName = displayName(tier, langSuffix);
        ChipSnapshot snapshot = new ChipSnapshot(
                ChipSnapshot.CURRENT_SCHEMA_VERSION,
                stableUuid(id),
                tier,
                ChipStatus.SEALED,
                displayName,
                ChipSnapshot.DEFAULT_THRESHOLD,
                0,
                complexity,
                faces,
                graph,
                Optional.empty()
        );
        return new TestChipDefinition(id, category, displayName, nameKey, "tooltip.chipforge." + langSuffix, snapshot);
    }

    /**
     * 获取预设芯片写入 NBT 的中文名称。
     *
     * <p>语言文件只影响界面展示，NBT 中保存稳定中文名，避免玩家打开编辑器时看到翻译键或占位符。</p>
     *
     * @param tier 芯片等级。
     * @param langSuffix 语言键后缀。
     * @return 预设芯片中文名称。
     */
    private static String displayName(ChipTier tier, String langSuffix) {
        return tierDisplayName(tier) + switch (langSuffix) {
            case "test_chip.and_gate" -> "与门测试芯片";
            case "test_chip.or_gate" -> "或门测试芯片";
            case "test_chip.not_gate" -> "非门测试芯片";
            case "test_chip.xor_gate" -> "异或门测试芯片";
            case "test_chip.half_adder" -> "半加器测试芯片";
            case "test_chip.comparator" -> "比较器测试芯片";
            case "test_chip.burn_test" -> "熔毁测试芯片";
            default -> throw new IllegalArgumentException("未知测试芯片语言键后缀: " + langSuffix);
        };
    }

    /**
     * 获取芯片等级中文前缀。
     *
     * @param tier 芯片等级。
     * @return 铜基、铁基或金基。
     */
    private static String tierDisplayName(ChipTier tier) {
        return switch (tier) {
            case COPPER -> "铜基";
            case IRON -> "铁基";
            case GOLD -> "金基";
        };
    }

    /**
     * 创建带等级前缀的预设 ID。
     *
     * @param tier 芯片等级。
     * @param id 逻辑类型 ID。
     * @return 形如 copper_and_gate 的稳定预设 ID。
     */
    private static String tierId(ChipTier tier, String id) {
        return tier.serializedName() + "_" + id;
    }

    /**
     * 从语言键后缀中提取测试芯片类型。
     *
     * @param langSuffix 形如 test_chip.and_gate 的语言键后缀。
     * @return and_gate 等短类型名。
     */
    private static String testChipKind(String langSuffix) {
        return langSuffix.substring("test_chip.".length());
    }

    /**
     * 创建稳定连线对象。
     *
     * @param id 连线 ID。
     * @param from 起点端口。
     * @param to 终点端口。
     * @return 逻辑图连线。
     */
    private static Wire wire(String id, PortRef from, PortRef to) {
        return new Wire(id, from, to);
    }

    /**
     * 创建补齐六面的 FaceConfig。
     *
     * @param configured 已配置的输入/输出面。
     * @return 未列出的方向全部禁用的六面配置。
     */
    private static FaceConfig faces(Map<Direction, FaceMode> configured) {
        EnumMap<Direction, FaceMode> modes = new EnumMap<>(Direction.class);
        for (Direction direction : Direction.values()) {
            modes.put(direction, FaceMode.DISABLED);
        }
        modes.putAll(configured);
        return new FaceConfig(modes);
    }

    /**
     * 根据预设 ID 生成稳定 UUID。
     *
     * @param id 预设 ID。
     * @return 不随运行过程变化的 UUID。
     */
    private static UUID stableUuid(String id) {
        return UUID.nameUUIDFromBytes(("chipforge:test-chip:" + id).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 建立预设 ID 索引。
     *
     * @param definitions 定义列表。
     * @return ID 到定义的不可变映射。
     */
    private static Map<String, TestChipDefinition> indexDefinitions(List<TestChipDefinition> definitions) {
        LinkedHashMap<String, TestChipDefinition> indexed = new LinkedHashMap<>();
        for (TestChipDefinition definition : definitions) {
            TestChipDefinition previous = indexed.put(definition.id(), definition);
            if (previous != null) {
                throw new IllegalStateException("测试芯片定义 ID 重复: " + definition.id());
            }
        }
        return Map.copyOf(indexed);
    }
}
