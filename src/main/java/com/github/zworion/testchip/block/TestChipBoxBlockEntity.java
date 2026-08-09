package com.github.zworion.testchip.block;

import com.github.zworion.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 测试芯片箱方块实体。
 *
 * <p>当前实体不持久化任何库存或配置，只用于让菜单能够绑定到一个世界坐标并进行 stillValid 校验。
 * 后续如果需要管理员开关、分页收藏或更多调试状态，可以在该实体上扩展，但不能把预设芯片作为真实库存保存。</p>
 */
public final class TestChipBoxBlockEntity extends BlockEntity {
    /**
     * 构造测试芯片箱方块实体。
     *
     * @param pos 方块坐标。
     * @param blockState 当前方块状态。
     */
    public TestChipBoxBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.TEST_CHIP_BOX.get(), pos, blockState);
    }
}
