package com.github.zworion.chip.block;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 逻辑芯片红石方向映射测试。
 *
 * <p>Minecraft 原版红石 API 的方向参数是反向语义，而芯片编辑器保存的是玩家看到的物理面。
 * 该测试固定两者之间的转换规则，避免后续修复面配置或红石传导问题时再次把输出方向反过来。</p>
 */
class LogicChipBlockRedstoneDirectionTest {
    /**
     * 红石查询方向应映射到对向的芯片物理输出面。
     *
     * <p>例如邻居用 EAST 查询芯片时，原版语义实际是在问芯片朝 WEST 发出的信号，
     * 因此玩家配置的 WEST 输出面才应该参与本次查询。</p>
     */
    @Test
    void redstoneQueryDirectionMapsToOppositePhysicalOutputFace() {
        assertEquals(Direction.WEST, LogicChipBlock.physicalOutputFaceForSignalQuery(Direction.EAST));
        assertEquals(Direction.EAST, LogicChipBlock.physicalOutputFaceForSignalQuery(Direction.WEST));
        assertEquals(Direction.NORTH, LogicChipBlock.physicalOutputFaceForSignalQuery(Direction.SOUTH));
        assertEquals(Direction.SOUTH, LogicChipBlock.physicalOutputFaceForSignalQuery(Direction.NORTH));
        assertEquals(Direction.DOWN, LogicChipBlock.physicalOutputFaceForSignalQuery(Direction.UP));
        assertEquals(Direction.UP, LogicChipBlock.physicalOutputFaceForSignalQuery(Direction.DOWN));
    }
}
