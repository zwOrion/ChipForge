package com.github.zworion.chip.item;

import com.github.zworion.chip.codec.ChipNbtCodec;
import com.github.zworion.chip.model.ChipSnapshot;
import com.github.zworion.chip.model.ChipStatus;
import com.github.zworion.chip.model.FaceMode;
import com.github.zworion.testchip.model.TestChipDefinition;
import com.github.zworion.testchip.service.TestChipCatalog;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.TypedEntityData;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 芯片方块物品数据组件测试。
 *
 * <p>测试芯片箱、挖掘掉落、后续复制和工坊生成都会依赖 ItemStack 上的 BlockEntity 数据组件。
 * 这里不启动真实世界，只验证 ChipSnapshot 写入物品组件后能够完整读回，避免玩家放置预置芯片后
 * BlockEntity 退回默认空草稿。</p>
 */
final class ChipItemDataTest {
    /**
     * 校验所有测试芯片预设通过方块实体数据组件读取后仍保留固化状态、图结构、连线和面配置。
     */
    @Test
    void preservesPresetSnapshotWhenStoredInTypedBlockEntityData() {
        for (TestChipDefinition definition : TestChipCatalog.all()) {
            ChipSnapshot expected = definition.snapshot();
            CompoundTag tag = ChipNbtCodec.write(expected);
            tag.putString("id", "chipforge:test_logic_chip");

            Optional<ChipSnapshot> restored = ChipItemData.readSnapshot(TypedEntityData.of("chipforge:test_logic_chip", tag), expected.tier());

            assertTrue(restored.isPresent(), definition.id());
            ChipSnapshot restoredSnapshot = restored.orElseThrow();
            assertEquals(expected.chipId(), restoredSnapshot.chipId(), definition.id());
            assertEquals(ChipStatus.SEALED, restoredSnapshot.status(), definition.id());
            assertEquals(expected.tier(), restoredSnapshot.tier(), definition.id());
            assertEquals(expected.name(), restoredSnapshot.name(), definition.id());
            assertFalse(restoredSnapshot.graph().elements().isEmpty(), definition.id());
            assertFalse(restoredSnapshot.graph().wires().isEmpty(), definition.id());
            assertHasInputAndOutputFace(restoredSnapshot, definition.id());
        }
    }

    /**
     * 校验芯片面配置至少包含一个输入面和一个输出面。
     *
     * @param snapshot 读回的测试芯片快照。
     * @param definitionId 失败提示中使用的测试芯片预设 ID。
     */
    private static void assertHasInputAndOutputFace(ChipSnapshot snapshot, String definitionId) {
        boolean hasInput = false;
        boolean hasOutput = false;
        for (Direction direction : Direction.values()) {
            FaceMode mode = snapshot.faceConfig().mode(direction);
            hasInput |= mode == FaceMode.INPUT;
            hasOutput |= mode == FaceMode.OUTPUT;
        }
        assertTrue(hasInput, definitionId);
        assertTrue(hasOutput, definitionId);
    }
}
