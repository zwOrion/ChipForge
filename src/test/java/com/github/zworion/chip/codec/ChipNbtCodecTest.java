package com.github.zworion.chip.codec;

import com.github.zworion.chip.model.BurnReason;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.ChipTier;
import com.github.zworion.chip.model.FaceConfig;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.logic.model.ElementType;
import com.github.zworion.logic.model.LogicElement;
import com.github.zworion.logic.model.LogicGraph;
import com.github.zworion.logic.model.PortRef;
import com.github.zworion.logic.model.PortRefs;
import com.github.zworion.logic.model.Wire;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片 NBT 编解码往返测试。
 *
 * <p>这些测试固定 BlockEntity 静态配置的持久化边界：正常芯片必须完整保存静态配置，
 * 熔毁芯片只能保留回收 metadata，损坏数据必须通过 readOrNewDraft 安全降级。</p>
 */
class ChipNbtCodecTest {
    /**
     * 草稿芯片写入再读取后，应保留身份、等级、名称、阈值、面配置和逻辑图。
     */
    @Test
    void draftChipRoundTripKeepsStaticConfiguration() {
        ChipSnapshot draft = editableDraft();

        ChipSnapshot decoded = ChipNbtCodec.read(ChipNbtCodec.write(draft));

        assertEquals(draft, decoded);
    }

    /**
     * 已固化芯片写入再读取后，应保留固化次数和最后固化复杂度。
     */
    @Test
    void sealedChipRoundTripKeepsCureCountAndComplexity() {
        ChipSnapshot sealed = editableDraft()
                .sealed(11)
                .adjusted()
                .sealed(11);

        ChipSnapshot decoded = ChipNbtCodec.read(ChipNbtCodec.write(sealed));

        assertEquals(ChipStatus.SEALED, decoded.status());
        assertEquals(2, decoded.cureCount());
        assertEquals(11, decoded.lastSealedComplexity());
        assertEquals(sealed, decoded);
    }

    /**
     * 熔毁芯片写入 NBT 时只能保留 status 和 metadata，不能写出可恢复的逻辑数据。
     */
    @Test
    void burntChipWriteKeepsOnlyStatusAndMetadata() {
        ChipSnapshot burnt = editableDraft()
                .sealed(11)
                .burnt(BurnReason.LIFETIME);

        CompoundTag tag = ChipNbtCodec.write(burnt);

        assertEquals(2, tag.size());
        assertEquals(ChipStatus.BURNT.serializedName(), tag.getStringOr(ChipNbtKeys.STATUS, ""));
        assertTrue(tag.contains(ChipNbtKeys.METADATA));
        assertFalse(tag.contains(ChipNbtKeys.SCHEMA_VERSION));
        assertFalse(tag.contains(ChipNbtKeys.CHIP_ID));
        assertFalse(tag.contains(ChipNbtKeys.NAME));
        assertFalse(tag.contains(ChipNbtKeys.THRESHOLD));
        assertFalse(tag.contains(ChipNbtKeys.CURE_COUNT));
        assertFalse(tag.contains(ChipNbtKeys.FACES));
        assertFalse(tag.contains(ChipNbtKeys.GRAPH));
    }

    /**
     * 熔毁芯片读取后应恢复 metadata 语义，同时模型层继续保持逻辑数据清空。
     */
    @Test
    void burntChipReadRestoresMetadataAndKeepsLogicCleared() {
        ChipSnapshot burnt = editableDraft()
                .sealed(11)
                .burnt(BurnReason.OVERCLOCK);

        ChipSnapshot decoded = ChipNbtCodec.read(ChipNbtCodec.write(burnt));

        assertEquals(ChipStatus.BURNT, decoded.status());
        assertEquals(ChipTier.ADVANCED, decoded.tier());
        assertEquals(11, decoded.lastSealedComplexity());
        assertTrue(decoded.faceConfig().isAllDisabled());
        assertEquals(LogicGraph.empty(), decoded.graph());
        assertTrue(decoded.burntMetadata().isPresent());
        assertEquals(ChipTier.ADVANCED, decoded.burntMetadata().get().tier());
        assertEquals(11, decoded.burntMetadata().get().complexity());
        assertEquals(BurnReason.OVERCLOCK, decoded.burntMetadata().get().burnReason());
    }

    /**
     * 缺省 schemaVersion 应按当前 schema 读取，兼容早期未写版本号的测试或存档片段。
     */
    @Test
    void missingSchemaVersionDefaultsToCurrentVersion() {
        CompoundTag tag = ChipNbtCodec.write(editableDraft());
        tag.remove(ChipNbtKeys.SCHEMA_VERSION);

        ChipSnapshot decoded = ChipNbtCodec.read(tag);

        assertEquals(ChipSnapshot.CURRENT_SCHEMA_VERSION, decoded.schemaVersion());
    }

    /**
     * 损坏的枚举值通过安全读取入口应降级为指定等级的新草稿芯片。
     */
    @Test
    void invalidSerializedEnumFallsBackToNewDraft() {
        CompoundTag tag = ChipNbtCodec.write(editableDraft());
        tag.putString(ChipNbtKeys.STATUS, "unknown-status");

        ChipSnapshot decoded = ChipNbtCodec.readOrNewDraft(tag, ChipTier.ELITE);

        assertEquals(ChipTier.ELITE, decoded.tier());
        assertEquals(ChipStatus.DRAFT, decoded.status());
        assertEquals(ChipSnapshot.DEFAULT_THRESHOLD, decoded.threshold());
        assertEquals(0, decoded.cureCount());
        assertTrue(decoded.faceConfig().isAllDisabled());
        assertEquals(LogicGraph.empty(), decoded.graph());
    }

    /**
     * 创建带复杂逻辑图和完整静态配置的测试草稿。
     *
     * @return 可用于 NBT 往返测试的草稿芯片。
     */
    private static ChipSnapshot editableDraft() {
        return ChipSnapshot.newDraft(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"), ChipTier.ADVANCED)
                .withDraftData("NBT往返测试芯片", 8, faceConfig(), graph());
    }

    /**
     * 创建覆盖输入、输出和禁用三种模式的六面配置。
     *
     * @return 测试用六面配置。
     */
    private static FaceConfig faceConfig() {
        return FaceConfig.allDisabled()
                .withMode(Direction.NORTH, FaceMode.INPUT)
                .withMode(Direction.EAST, FaceMode.INPUT)
                .withMode(Direction.SOUTH, FaceMode.OUTPUT)
                .withMode(Direction.UP, FaceMode.OUTPUT);
    }

    /**
     * 创建包含普通门和 MAP 参数的逻辑图。
     *
     * @return 测试用逻辑图。
     */
    private static LogicGraph graph() {
        LogicElement and = new LogicElement("and1", ElementType.AND, 1, 2, Map.of());
        LogicElement mapper = new LogicElement(
                "map1",
                ElementType.MAP,
                3,
                4,
                Map.of("inputCount", "1", "outputCount", "2", "table", "1=7,15")
        );
        return new LogicGraph(
                LogicGraph.CURRENT_SCHEMA_VERSION,
                List.of(and, mapper),
                List.of(
                        wire("w1", PortRefs.externalPin(Direction.NORTH), port("and1", "in0")),
                        wire("w2", PortRefs.externalPin(Direction.EAST), port("and1", "in1")),
                        wire("w3", port("and1", "out"), port("map1", "in0")),
                        wire("w4", port("map1", "out0"), PortRefs.externalPin(Direction.SOUTH)),
                        wire("w5", port("map1", "out1"), PortRefs.externalPin(Direction.UP))
                )
        );
    }

    /**
     * 创建内部元件端口引用。
     *
     * @param ownerId 元件 ID。
     * @param portId 端口 ID。
     * @return 端口引用。
     */
    private static PortRef port(String ownerId, String portId) {
        return new PortRef(ownerId, portId);
    }

    /**
     * 创建连线。
     *
     * @param id 连线 ID。
     * @param from 起点端口。
     * @param to 终点端口。
     * @return 连线实例。
     */
    private static Wire wire(String id, PortRef from, PortRef to) {
        return new Wire(id, from, to);
    }
}
